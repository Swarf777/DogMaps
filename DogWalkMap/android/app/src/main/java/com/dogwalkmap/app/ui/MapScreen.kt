package com.dogwalkmap.app.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.DirectionsWalk
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.dogwalkmap.app.AppContainer
import com.dogwalkmap.app.data.PlaceNote
import com.dogwalkmap.app.location.GeoUtils
import com.dogwalkmap.app.location.WalkTrackingService
import com.google.android.gms.location.LocationServices
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private enum class MapMode(val label: String, val type: MapType) {
    STREET("Street", MapType.NORMAL),
    SATELLITE("Satellite", MapType.SATELLITE),
    HYBRID("Hybrid", MapType.HYBRID),
}

@OptIn(ExperimentalMaterial3Api::class)
@SuppressLint("MissingPermission")
@Composable
fun MapScreen(container: AppContainer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = container.database
    val settings by container.settings.settings.collectAsState()

    fun hasLocationPermission() = ContextCompat.checkSelfPermission(
        context, Manifest.permission.ACCESS_FINE_LOCATION
    ) == PackageManager.PERMISSION_GRANTED

    var locationGranted by remember { mutableStateOf(hasLocationPermission()) }
    var mapMode by rememberSaveable { mutableStateOf(MapMode.STREET) }
    var editingNote by remember { mutableStateOf<PlaceNote?>(null) }

    val startCenter = container.mapCenter.value ?: LatLng(46.8721, -113.9940) // Missoula, MT until GPS is available
    val camera = rememberCameraPositionState {
        position = CameraPosition.fromLatLngZoom(startCenter, if (container.mapCenter.value == null) 12f else 15f)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result -> locationGranted = result[Manifest.permission.ACCESS_FINE_LOCATION] == true || hasLocationPermission() }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { WalkTrackingService.start(context) } // walk still records if notifications are denied

    LaunchedEffect(Unit) {
        if (!locationGranted) {
            permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }

    // First fix: jump to the user's location once.
    LaunchedEffect(locationGranted) {
        if (locationGranted && container.mapCenter.value == null) {
            runCatching {
                LocationServices.getFusedLocationProviderClient(context).lastLocation.await()
            }.getOrNull()?.let { loc ->
                camera.animate(CameraUpdateFactory.newLatLngZoom(LatLng(loc.latitude, loc.longitude), 15f))
            }
        }
    }

    // Remember the map center for "Ask Claude" whenever the camera stops moving.
    LaunchedEffect(camera.isMoving) {
        if (!camera.isMoving) container.mapCenter.value = camera.position.target
    }

    // Requests from other tabs to show a place.
    val focus by container.focusRequest.collectAsState()
    LaunchedEffect(focus) {
        focus?.let {
            camera.animate(CameraUpdateFactory.newLatLngZoom(it, 16f))
            container.focusRequest.value = null
        }
    }

    val notes by db.placeNoteDao().observeAll().collectAsState(initial = emptyList())
    val contacts by db.dogContactDao().observeAll().collectAsState(initial = emptyList())
    val activeWalkId by WalkTrackingService.activeWalkId.collectAsState()
    val selectedWalkId by container.selectedWalkId.collectAsState()

    val activeWalk by remember(activeWalkId) {
        activeWalkId?.let { db.walkDao().observe(it) } ?: flowOf(null)
    }.collectAsState(initial = null)
    val activePoints by remember(activeWalkId) {
        activeWalkId?.let { db.walkDao().observePoints(it) } ?: flowOf(emptyList())
    }.collectAsState(initial = emptyList())
    val selectedPoints by remember(selectedWalkId) {
        selectedWalkId?.let { db.walkDao().observePoints(it) } ?: flowOf(emptyList())
    }.collectAsState(initial = emptyList())

    // Ticks once a second so the walk timer updates.
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(activeWalkId) {
        while (activeWalkId != null) { now = System.currentTimeMillis(); delay(1000) }
    }

    Box(Modifier.fillMaxSize()) {
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = camera,
            properties = MapProperties(mapType = mapMode.type, isMyLocationEnabled = locationGranted),
            uiSettings = MapUiSettings(myLocationButtonEnabled = false, zoomControlsEnabled = false),
            onMapLongClick = { latLng ->
                editingNote = PlaceNote(title = "", latitude = latLng.latitude, longitude = latLng.longitude)
            },
        ) {
            if (selectedPoints.size > 1) {
                Polyline(points = selectedPoints.map { LatLng(it.latitude, it.longitude) }, color = Color(0xFF1E88E5), width = 12f)
            }
            if (activePoints.size > 1) {
                Polyline(points = activePoints.map { LatLng(it.latitude, it.longitude) }, color = Color(0xFFE53935), width = 14f)
            }
            notes.forEach { note ->
                Marker(
                    state = MarkerState(LatLng(note.latitude, note.longitude)),
                    title = note.title.ifBlank { "Note" },
                    snippet = note.body.take(80),
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE),
                    onInfoWindowClick = { editingNote = note },
                )
            }
            contacts.filter { it.latitude != null && it.longitude != null }.forEach { c ->
                Marker(
                    state = MarkerState(LatLng(c.latitude!!, c.longitude!!)),
                    title = c.name,
                    snippet = c.category.label + if (c.phone.isNotBlank()) " · ${c.phone}" else "",
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_ORANGE),
                )
            }
        }

        // Top controls: map type + walk stats
        Column(
            Modifier.align(Alignment.TopCenter).padding(12.dp).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Card {
                SingleChoiceSegmentedButtonRow(Modifier.padding(4.dp)) {
                    MapMode.entries.forEachIndexed { i, mode ->
                        SegmentedButton(
                            selected = mapMode == mode,
                            onClick = { mapMode = mode },
                            shape = SegmentedButtonDefaults.itemShape(i, MapMode.entries.size),
                        ) { Text(mode.label) }
                    }
                }
            }
            activeWalk?.let { w ->
                Card {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text(GeoUtils.formatDistance(w.distanceMeters, settings.imperialUnits), style = MaterialTheme.typography.titleMedium)
                        Text(GeoUtils.formatDuration(now - w.startedAt), style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
        }

        // Center crosshair hint for "add note here"
        Text("+", Modifier.align(Alignment.Center), style = MaterialTheme.typography.headlineMedium, color = Color.Black.copy(alpha = 0.5f))

        // Bottom-right controls
        Column(
            Modifier.align(Alignment.BottomEnd).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.End,
        ) {
            SmallFloatingActionButton(onClick = {
                if (!locationGranted) {
                    permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                } else scope.launch {
                    runCatching { LocationServices.getFusedLocationProviderClient(context).lastLocation.await() }
                        .getOrNull()?.let { camera.animate(CameraUpdateFactory.newLatLngZoom(LatLng(it.latitude, it.longitude), 16f)) }
                }
            }) { Icon(Icons.Filled.MyLocation, contentDescription = "My location") }

            SmallFloatingActionButton(onClick = {
                val c = camera.position.target
                editingNote = PlaceNote(title = "", latitude = c.latitude, longitude = c.longitude)
            }) { Icon(Icons.Filled.AddLocationAlt, contentDescription = "Add note at map center") }

            if (activeWalkId == null) {
                ExtendedFloatingActionButton(
                    onClick = {
                        if (!locationGranted) {
                            permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                        } else if (Build.VERSION.SDK_INT >= 33 &&
                            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                        ) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            WalkTrackingService.start(context)
                        }
                    },
                    icon = { Icon(Icons.Filled.DirectionsWalk, null) },
                    text = { Text("Start walk") },
                )
            } else {
                ExtendedFloatingActionButton(
                    onClick = { WalkTrackingService.stop(context) },
                    icon = { Icon(Icons.Filled.Stop, null, Modifier.size(24.dp)) },
                    text = { Text("Finish walk") },
                    containerColor = MaterialTheme.colorScheme.errorContainer,
                )
            }
        }
    }

    editingNote?.let { note ->
        NoteEditorDialog(
            initial = note,
            onDismiss = { editingNote = null },
            onSave = { updated -> scope.launch { db.placeNoteDao().upsert(updated) }; editingNote = null },
            onDelete = if (note.id != 0L) ({ scope.launch { db.placeNoteDao().delete(note) }; editingNote = null }) else null,
        )
    }
}
