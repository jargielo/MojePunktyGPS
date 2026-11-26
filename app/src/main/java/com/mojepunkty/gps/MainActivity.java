package com.mojepunkty.gps;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ListView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity implements LocationListener {

    private static final int PERMISSION_REQUEST_CODE = 100;
    private static final String PREF_NAME = "gps_points_pref";
    private static final String KEY_POINTS = "saved_points";

    private LocationManager locationManager;
    private Location currentLocation;

    private TextView tvCurrentLocation;
    private Button btnSavePoint;
    private ListView listViewPoints;

    private List<GpsPoint> pointsList = new ArrayList<>();
    private PointsAdapter pointsAdapter;

    public static class GpsPoint {
        String name;
        double latitude;
        double longitude;

        public GpsPoint(String name, double latitude, double longitude) {
            this.name = name;
            this.latitude = latitude;
            this.longitude = longitude;
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvCurrentLocation = findViewById(R.id.tvCurrentLocation);
        btnSavePoint = findViewById(R.id.btnSavePoint);
        listViewPoints = findViewById(R.id.listViewPoints);

        pointsAdapter = new PointsAdapter();
        listViewPoints.setAdapter(pointsAdapter);

        locationManager = (LocationManager) getSystemService(Context.LOCATION_SERVICE);

        btnSavePoint.setOnClickListener(v -> showSaveDialog());

        checkLocationPermission();
    }

    private void checkLocationPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION)
                != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this,
                    new String[]{Manifest.permission.ACCESS_FINE_LOCATION},
                    PERMISSION_REQUEST_CODE);
        } else {
            startLocationUpdates();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == PERMISSION_REQUEST_CODE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                startLocationUpdates();
            } else {
                Toast.makeText(this, "Wymagane uprawnienie GPS!", Toast.LENGTH_LONG).show();
            }
        }
    }

    private void startLocationUpdates() {
        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 1, this);
        Location lastKnown = locationManager.getLastKnownLocation(LocationManager.GPS_PROVIDER);
        if (lastKnown != null) {
            onLocationChanged(lastKnown);
        }
        loadPoints();
    }

    @Override
    public void onLocationChanged(@NonNull Location location) {
        currentLocation = location;
        btnSavePoint.setEnabled(true);
        String info = String.format(Locale.getDefault(),
                "Szer: %.6f\nDług: %.6f\nDokładność: %.1f m",
                location.getLatitude(), location.getLongitude(), location.getAccuracy());
        tvCurrentLocation.setText(info);
        pointsAdapter.notifyDataSetChanged();
    }

    @Override
    public void onStatusChanged(String provider, int status, Bundle extras) {}

    @Override
    public void onProviderEnabled(@NonNull String provider) {}

    @Override
    public void onProviderDisabled(@NonNull String provider) {
        Toast.makeText(this, "GPS jest wyłączony!", Toast.LENGTH_SHORT).show();
    }

    private void showSaveDialog() {
        if (currentLocation == null) {
            Toast.makeText(this, "Brak aktualnej pozycji GPS", Toast.LENGTH_SHORT).show();
            return;
        }

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        builder.setTitle("Zapisz punkt GPS");

        final EditText input = new EditText(this);
        input.setHint("Nazwa punktu");
        input.setTextColor(getResources().getColor(android.R.color.white, null));
        builder.setView(input);

        builder.setPositiveButton("Zapisz", (dialog, which) -> {
            String name = input.getText().toString().trim();
            if (name.isEmpty()) {
                name = "Punkt " + (pointsList.size() + 1);
            }
            savePoint(name, currentLocation.getLatitude(), currentLocation.getLongitude());
        });
        builder.setNegativeButton("Anuluj", (dialog, which) -> dialog.cancel());

        builder.show();
    }

    private void savePoint(String name, double lat, double lon) {
        pointsList.add(new GpsPoint(name, lat, lon));
        savePointsToJson();
        pointsAdapter.notifyDataSetChanged();
        Toast.makeText(this, "Zapisano punkt: " + name, Toast.LENGTH_SHORT).show();
    }

    private void savePointsToJson() {
        JSONArray jsonArray = new JSONArray();
        for (GpsPoint p : pointsList) {
            JSONObject obj = new JSONObject();
            try {
                obj.put("name", p.name);
                obj.put("lat", p.latitude);
                obj.put("lon", p.longitude);
                jsonArray.put(obj);
            } catch (JSONException e) {
                e.printStackTrace();
            }
        }
        SharedPreferences prefs = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        prefs.edit().putString(KEY_POINTS, jsonArray.toString()).apply();
    }

    private void loadPoints() {
        pointsList.clear();
        SharedPreferences prefs = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        String jsonStr = prefs.getString(KEY_POINTS, null);
        if (jsonStr != null) {
            try {
                JSONArray jsonArray = new JSONArray(jsonStr);
                for (int i = 0; i < jsonArray.length(); i++) {
                    JSONObject obj = jsonArray.getJSONObject(i);
                    String name = obj.getString("name");
                    double lat = obj.getDouble("lat");
                    double lon = obj.getDouble("lon");
                    pointsList.add(new GpsPoint(name, lat, lon));
                }
            } catch (JSONException e) {
                e.printStackTrace();
            }
        }
        pointsAdapter.notifyDataSetChanged();
    }

    private class PointsAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return pointsList.size();
        }

        @Override
        public Object getItem(int position) {
            return pointsList.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            if (convertView == null) {
                convertView = LayoutInflater.from(MainActivity.this).inflate(R.layout.item_point, parent, false);
            }

            GpsPoint point = pointsList.get(position);

            TextView tvName = convertView.findViewById(R.id.tvPointName);
            TextView tvCoords = convertView.findViewById(R.id.tvPointCoords);
            TextView tvDistance = convertView.findViewById(R.id.tvPointDistance);
            Button btnNavigate = convertView.findViewById(R.id.btnNavigate);
            Button btnDelete = convertView.findViewById(R.id.btnDelete);

            tvName.setText(point.name);
            tvCoords.setText(String.format(Locale.getDefault(), "%.6f, %.6f", point.latitude, point.longitude));

            if (currentLocation != null) {
                float[] results = new float[1];
                Location.distanceBetween(currentLocation.getLatitude(), currentLocation.getLongitude(),
                        point.latitude, point.longitude, results);
                float distance = results[0];
                if (distance >= 1000) {
                    tvDistance.setText(String.format(Locale.getDefault(), "Dystans: %.2f km", distance / 1000f));
                } else {
                    tvDistance.setText(String.format(Locale.getDefault(), "Dystans: %.1f m", distance));
                }
            } else {
                tvDistance.setText("Dystans: --");
            }

            btnNavigate.setOnClickListener(v -> {
                String uri = String.format(Locale.ENGLISH, "geo:%f,%f?q=%f,%f(%s)",
                        point.latitude, point.longitude, point.latitude, point.longitude, Uri.encode(point.name));
                Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(uri));
                intent.setPackage("com.google.android.apps.maps");
                try {
                    startActivity(intent);
                } catch (Exception e) {
                    Intent fallbackIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(uri));
                    startActivity(fallbackIntent);
                }
            });

            btnDelete.setOnClickListener(v -> {
                pointsList.remove(position);
                savePointsToJson();
                notifyDataSetChanged();
                Toast.makeText(MainActivity.this, "Usunięto punkt", Toast.LENGTH_SHORT).show();
            });

            return convertView;
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (locationManager != null) {
            locationManager.removeUpdates(this);
        }
    }
}
