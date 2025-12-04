package com.example.aparcamientos_alejandro_gomez;

import android.Manifest.permission;
import android.os.Bundle;

import androidx.activity.EdgeToEdge;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;
import android.Manifest;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Bundle;
import android.os.StrictMode;
import android.preference.PreferenceManager;
import android.widget.EditText;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import org.osmdroid.api.IMapController;
import org.osmdroid.config.Configuration;
import org.osmdroid.events.MapEventsReceiver;
import org.osmdroid.util.GeoPoint;
import org.osmdroid.views.MapView;
import org.osmdroid.views.overlay.Marker;
import org.osmdroid.views.overlay.MapEventsOverlay;
import org.osmdroid.views.overlay.Polygon;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;

public class MainActivity extends AppCompatActivity {

    EditText txtLatitud, txtLongitud; // para guardar las coords de la latitud y longitud
    MapView map; // para mostrar el mapa
    Marker marker; // para el marcador de la ubicación dentro del mapa
    ArrayList<Marker> listaParkings = new ArrayList<>(); // una lista de aparcamientos
    Polygon sombra = null; // el área sombreada con los aparcamientos disponibles
    private static final int LOCATION_REQUEST_CODE = 100; // permisos de localización

    private void solicitarPermisos() {
        if (ContextCompat.checkSelfPermission(this, permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{
                            permission.ACCESS_FINE_LOCATION,
                            permission.ACCESS_COARSE_LOCATION
                    }, LOCATION_REQUEST_CODE);
        }
    }
    private GeoPoint obtenerMiUbicacion(){
        try {
            LocationManager lm = (LocationManager) getSystemService(LOCATION_SERVICE);
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                    != PackageManager.PERMISSION_GRANTED) {
                return null;
            }

            Location loc = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER);

            if(loc == null){
                loc = lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER);
            }

            if(loc == null){
                return null;
            }

            return new GeoPoint(loc.getLatitude(), loc.getLongitude());

        } catch (Exception e){
            e.printStackTrace();
            return null;
        }
    }

    private void actualizarDatos(GeoPoint p){
        txtLatitud.setText("" + p.getLatitude());
        txtLongitud.setText("" + p.getLongitude());
    }

    private void moverMarcador(GeoPoint p){
        map.getOverlays().remove(marker); // eliminamos el marcador
        marker = new Marker(map); // lo creamos de nuevo

        marker.setPosition(p);
        marker.setTitle("Aquí Estás");

        map.getOverlays().add(marker);

        map.getController().animateTo(p);
    }

    private void eliminarParkingsPrevios(){
        for (Marker m : listaParkings) {
            map.getOverlays().remove(marker);
        }
        listaParkings.clear();
    }

    private void eliminarSombra(){
        if(sombra != null){
            map.getOverlays().remove(sombra);
        }
    }

    private void buscarParkings(GeoPoint p){
        eliminarParkingsPrevios();
        eliminarSombra();

        try {
            String url = "https://overpass.private.coffee/api/interpreter?data=" +
                    "[out:json];(" +
                    "node[\"amenity\"=\"parking\"](around:300," + p.getLatitude() + "," +
                    p.getLongitude() + ");" +
                    "way[\"parking\"=\"street_side\"](around:300," + p.getLatitude() + ","
                    + p.getLongitude() + ");" +
                    ");out center;";

            URL peticion = new URL(url);
            HttpURLConnection conn = (HttpURLConnection) peticion.openConnection();

            conn.setRequestMethod("GET"); // Parte completada

            BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()));
            StringBuilder sb = new StringBuilder();
            String linea;

            while ((linea = br.readLine()) != null) {
                sb.append(linea);
            }
            JSONObject json = new JSONObject(sb.toString());
            JSONArray elementos = json.getJSONArray("elements");

            ArrayList<GeoPoint> puntos = new ArrayList<>(); // Parte completada

    // Recorremos todos los elementos devueltos por Overpass
            for (int i = 0; i < elementos.length(); i++) {
                JSONObject e = elementos.getJSONObject(i);

                //creamos dos variables de tipo doublé lat y lon.
                double lat;
                double lon;

    // Si es un nodo, la latitud y longitud están directamente en e
                if (e.getString("type").equals("node")) {
                    lat = e.getDouble("lat");
                    lon = e.getDouble("lon");
                } else {
    // Si es un "way", la latitud está en e.center.lat y e.center.lon
                    JSONObject center = e.getJSONObject("center");
                    lat = center.getDouble("lat");
                    lon = center.getDouble("lon");
                }
    // Creamos el punto para el parking
                GeoPoint park = new GeoPoint(lat, lon); // le pasamos lat y lon
                puntos.add(park); // Lo añadimos para el futuro polígono de áreas

    // Creamos un marcador en el mapa para este parking
                Marker mk = new Marker(map); //le pasamos el mapa
                mk.setPosition(park); // le pasamos el punto del parking
    // Texto al pulsar en el marcador (poner entrecomillado Aparcamiento)
                mk.setTitle("Aparcamiento");

    // Ajuste visual del icono para ello, llamamos a Marker.ANCHOR_CENTER y Marker.ANCHOR_BOTTOM
                mk.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM);
    // Añadimos el marcador (mk) a la lista y al mapa
                listaParkings.add(mk);
                map.getOverlays().add(mk);
            }
    // Si se han encontrado parkings, dibujamos una sombra (polígono)
    // Si puntos sombra NO es vacío… llamamos a isEmpty() y le colocamos la
    // exclamación para la negación (!) detrás de puntosSombra.
            if (!puntos.isEmpty() ) {
                sombra = new Polygon(); // sombra será igual a un nuevo polígono
                sombra.setPoints(puntos); // puntos del polígono con puntosSombra
                sombra.setFillColor(0x55FFAA00); // Color amarillo semitransparente
                sombra.setStrokeColor(0xFFFFAA00); // Borde amarillo
                sombra.setStrokeWidth(4);
                map.getOverlays().add(sombra);// Añadimos la sombra al mapa
            }
    // Forzamos la actualización del mapa para que aparezcan los nuevos elementos,
    // para ello map llamará al metodo invalidate().
            map.invalidate();

        } catch (Exception e) {
            e.printStackTrace();
        }
    }




    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        StrictMode.setThreadPolicy(new StrictMode.ThreadPolicy.Builder().permitAll().build());
        Configuration.getInstance().load(getApplicationContext(),
                PreferenceManager.getDefaultSharedPreferences(getApplicationContext())
        );

// Aquí referenciamos al layout del activity_main.xml
// Hacemos setContentView donde R accede a layout y desde éste a activity_main

        setContentView(R.layout.activity_main); // Parte completada

// Inicializamos los atributos con los valores del activity_main
// Tienes que inicializar 3
// txtLatitud debe ser igual a findViewById y dentro, R accede a id y éste a
// txtLatitud. Haz lo mismo con txtLongitud
// Por último, map será igual a findViewById y dentro R accede a id y éste a map.
        txtLatitud = findViewById(R.id.txtLatitud);
        txtLongitud = findViewById(R.id.txtLongitud);
        map = findViewById(R.id.map);

        map.setMultiTouchControls(true);

// Pedir permisos de ubicación (llamar al metodo solicitarPermiso())
        solicitarPermisos();

// Intentar obtener la ubicación inicial
// Creamos un objeto de tipo GeoPoint llamado ubicacionInicial = obtenerMiUbicacion()
        GeoPoint ubicacionInicial = obtenerMiUbicacion();

        if (ubicacionInicial == null) {
            Toast.makeText(this, "No se pudo obtener ubicación. " +
                    "Usando IES CAÑADA DE LA ENCINA.", Toast.LENGTH_SHORT).show();
// aquí puedes geolocalizar el punto que quieras, por defecto ponemos el IES CAÑADA DE
// LA ENCINA. Si conectas tu móvil, te geolocaliza el punto donde estés.
            ubicacionInicial = new GeoPoint(39.4477292, -1.7555089);
        }
        IMapController controller = map.getController();
        controller.setZoom(16.0);
        controller.setCenter(ubicacionInicial);

// Finalmente, hacemos que marker = new Marker(map) y a marker le hacemos un
// setPosition pasándole como parámetro ubicacionInicial. Luego a marker le ponemos con
// setTitle el texto entrecomillado “Tu ubicación” y hacemos unmap.getOverlays().add(marker);
        marker = new Marker(map);
        marker.setPosition(ubicacionInicial);
        marker.setTitle("Tu ubicación");
        map.getOverlays().add(marker);

        MapEventsReceiver eventsReceiver = new MapEventsReceiver() {
            @Override
            public boolean singleTapConfirmedHelper(GeoPoint p) {
//debe llamar a actualizarDatos, moverMarcardor y buscarParkings pasándole el
// punto como parámetro a los métodos.
                actualizarDatos(p);
                moverMarcador(p);
                buscarParkings(p);
// devolver verdadero
                return true;
            }
            @Override
            public boolean longPressHelper(GeoPoint p) {
//debe llamar y devolver exactamente lo mismo que el metodo anterior.
                actualizarDatos(p);
                moverMarcador(p);
                buscarParkings(p);
                return true;
            }
        };
        MapEventsOverlay overlay = new MapEventsOverlay(eventsReceiver);
        map.getOverlays().add(overlay);




        EdgeToEdge.enable(this);
        setContentView(R.layout.activity_main);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });
    }
}