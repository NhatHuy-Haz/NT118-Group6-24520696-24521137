package com.example.nt118_group6_24520696_24521137.feature.clinic;

import com.example.nt118_group6_24520696_24521137.R;
import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.navigation.Navigation;

import com.bumptech.glide.Glide;
import com.example.nt118_group6_24520696_24521137.data.ImageUtils;
import com.example.nt118_group6_24520696_24521137.data.remote.dto.ClinicDto;
import com.example.nt118_group6_24520696_24521137.data.repository.ClinicRepository;
import com.example.nt118_group6_24520696_24521137.data.repository.Resource;
import com.google.android.material.card.MaterialCardView;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.mapbox.geojson.LineString;
import com.mapbox.geojson.Point;
import com.mapbox.maps.CameraOptions;
import com.mapbox.maps.EdgeInsets;
import com.mapbox.maps.MapView;
import com.mapbox.maps.Style;
import com.mapbox.maps.plugin.animation.CameraAnimationsUtils;
import com.mapbox.maps.plugin.animation.MapAnimationOptions;
import com.mapbox.maps.plugin.annotation.AnnotationConfig;
import com.mapbox.maps.plugin.annotation.AnnotationPlugin;
import com.mapbox.maps.plugin.annotation.AnnotationsUtils;
import com.mapbox.maps.plugin.annotation.generated.OnPointAnnotationClickListener;
import com.mapbox.maps.plugin.annotation.generated.PointAnnotation;
import com.mapbox.maps.plugin.annotation.generated.PointAnnotationManager;
import com.mapbox.maps.plugin.annotation.generated.PointAnnotationManagerKt;
import com.mapbox.maps.plugin.annotation.generated.PointAnnotationOptions;
import com.mapbox.maps.plugin.annotation.generated.PolylineAnnotation;
import com.mapbox.maps.plugin.annotation.generated.PolylineAnnotationManager;
import com.mapbox.maps.plugin.annotation.generated.PolylineAnnotationManagerKt;
import com.mapbox.maps.plugin.annotation.generated.PolylineAnnotationOptions;
import com.mapbox.maps.plugin.locationcomponent.LocationComponentPlugin;
import com.mapbox.maps.plugin.locationcomponent.LocationComponentUtils;
import com.mapbox.maps.plugin.locationcomponent.generated.LocationComponentSettings;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

public class ClinicMapFragment extends Fragment {

    // Tá»a Ä‘á»™ trung tÃ¢m TP.HCM
    private static final double HCM_LAT = 10.7769;
    private static final double HCM_LNG = 106.7009;
    private static final double DEFAULT_ZOOM = 12.0;

    private MapView mapView;
    private FloatingActionButton fabMyLocation;
    private MaterialCardView cardClinicInfo;
    private ImageView imgClinicThumb;
    private TextView tvClinicName, tvClinicAddress, tvClinicRating, tvClinicDistance;
    private com.google.android.material.button.MaterialButton btnViewDetails, btnDirections;

    private ClinicRepository clinicRepository;
    private PointAnnotationManager pointAnnotationManager;
    private PolylineAnnotationManager polylineAnnotationManager;
    private final OkHttpClient httpClient = new OkHttpClient();

    // LÆ°u mapping tá»« annotation -> clinic Ä‘á»ƒ xá»­ lÃ½ click
    private final Map<String, ClinicDto> annotationClinicMap = new HashMap<>();

    private String targetClinicId = null;
    private double targetLat = Double.NaN;
    private double targetLng = Double.NaN;
    private boolean autoDirections = false;
    private String searchQuery = null;

    // Vá»‹ trÃ­ ngÆ°á»i dÃ¹ng hiá»‡n táº¡i
    private double userLat = HCM_LAT;
    private double userLng = HCM_LNG;
    private boolean hasUserLocation = false;

    // Clinic Ä‘ang Ä‘Æ°á»£c chá»n (Ä‘á»ƒ váº½ route)
    private ClinicDto selectedClinic = null;

    // Launcher xin quyá»n vá»‹ trÃ­
    private ActivityResultLauncher<String[]> locationPermissionLauncher;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        clinicRepository = ClinicRepository.getInstance(requireContext());

        if (getArguments() != null) {
            targetClinicId = getArguments().getString("clinicId");
            if (getArguments().containsKey("targetLat")) {
                targetLat = getArguments().getDouble("targetLat", Double.NaN);
            }
            if (getArguments().containsKey("targetLng")) {
                targetLng = getArguments().getDouble("targetLng", Double.NaN);
            }
            autoDirections = getArguments().getBoolean("autoDirections", false);
            searchQuery = getArguments().getString("search_query");
        }

        // ÄÄƒng kÃ½ launcher xin quyá»n vá»‹ trÃ­
        locationPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestMultiplePermissions(),
                result -> {
                    Boolean fine = result.getOrDefault(Manifest.permission.ACCESS_FINE_LOCATION, false);
                    Boolean coarse = result.getOrDefault(Manifest.permission.ACCESS_COARSE_LOCATION, false);
                    if (Boolean.TRUE.equals(fine) || Boolean.TRUE.equals(coarse)) {
                        enableLocationComponent();
                    }
                }
        );
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_clinic_map, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        mapView        = view.findViewById(R.id.mapView);
        fabMyLocation  = view.findViewById(R.id.fab_my_location);
        cardClinicInfo = view.findViewById(R.id.card_clinic_info);
        imgClinicThumb = view.findViewById(R.id.img_clinic_thumb);
        tvClinicName   = view.findViewById(R.id.tv_clinic_name);
        tvClinicAddress= view.findViewById(R.id.tv_clinic_address);
        tvClinicRating  = view.findViewById(R.id.tv_clinic_rating);
        tvClinicDistance= view.findViewById(R.id.tv_clinic_distance);
        btnViewDetails = view.findViewById(R.id.btn_view_details);
        btnDirections  = view.findViewById(R.id.btn_directions);

        // NÃºt Back
        View btnBack = view.findViewById(R.id.btn_back_map);
        if (btnBack != null) {
            btnBack.setOnClickListener(v -> Navigation.findNavController(view).navigateUp());
        }

        // Khá»Ÿi táº¡o báº£n Ä‘á»“ Mapbox vá»›i style máº·c Ä‘á»‹nh
        mapView.getMapboxMap().loadStyleUri(Style.MAPBOX_STREETS, style -> {
            // Style Ä‘Ã£ táº£i xong â†’ khá»Ÿi táº¡o annotation managers vÃ  táº£i clinic
            initAnnotationManagers();
            fetchAndPlaceClinics();

            // Xin quyá»n vá»‹ trÃ­ sau khi báº£n Ä‘á»“ sáºµn sÃ ng
            requestLocationPermission();
        });

        // FAB "My Location": bay vá» vá»‹ trÃ­ ngÆ°á»i dÃ¹ng & táº£i láº¡i clinic theo vá»‹ trÃ­ thá»±c
        fabMyLocation.setOnClickListener(v -> {
            flyTo(userLat, userLng, 14.0);
            if (hasUserLocation) {
                fetchAndPlaceClinics();
            }
        });
    }

    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    // Annotation Managers
    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    private void initAnnotationManagers() {
        AnnotationPlugin annotationPlugin = AnnotationsUtils.getAnnotations(mapView);

        polylineAnnotationManager = PolylineAnnotationManagerKt.createPolylineAnnotationManager(annotationPlugin, new AnnotationConfig());

        pointAnnotationManager = PointAnnotationManagerKt.createPointAnnotationManager(annotationPlugin, new AnnotationConfig());

        // Xá»­ lÃ½ click marker
        pointAnnotationManager.addClickListener((OnPointAnnotationClickListener) annotation -> {
            ClinicDto clinic = annotationClinicMap.get(annotation.getId());
            if (clinic != null) {
                showClinicCard(clinic);
                flyTo(clinic.getLatitude(), clinic.getLongitude(), 15.0);
            }
            return true;
        });
    }

    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    // Táº£i danh sÃ¡ch phÃ²ng khÃ¡m & Ä‘áº·t marker
    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    private void fetchAndPlaceClinics() {
        Bundle args = getArguments();

        // Ưu tiên danh sách đã tìm kiếm/lọc từ màn hình danh sách
        if (args != null && args.containsKey("clinic_list")) {
            List<ClinicDto> passedClinics = new ArrayList<>();
            Object raw = args.getSerializable("clinic_list");
            if (raw instanceof List) {
                for (Object item : (List<?>) raw) {
                    if (item instanceof ClinicDto) {
                        passedClinics.add((ClinicDto) item);
                    }
                }
            }
            placeClinicMarkers(passedClinics);
            return;
        }

        // Mở trực tiếp Map (vd: từ clinic_detail) -> gọi API
        Double lat = hasUserLocation ? userLat : null;
        Double lng = hasUserLocation ? userLng : null;

        clinicRepository.listClinics(searchQuery, null, lat, lng, null, result -> {
            if (!isAdded()) return;
            if (result.getStatus() == Resource.Status.SUCCESS && result.getData() != null) {
                placeClinicMarkers(result.getData());
            }
        });
    }

    private void placeClinicMarkers(List<ClinicDto> clinics) {
        if (pointAnnotationManager == null) return;

        // XÃ³a marker cÅ©
        pointAnnotationManager.deleteAll();
        annotationClinicMap.clear();

        if (clinics == null || clinics.isEmpty()) {
            Toast.makeText(requireContext(), "No clinics to display on the map", Toast.LENGTH_SHORT).show();
            if (!hasUserLocation) {
                flyTo(HCM_LAT, HCM_LNG, DEFAULT_ZOOM);
            }
            return;
        }

        List<Point> markerPoints = new ArrayList<>();

        // Láº¥y bitmap icon marker tá»« vector drawable ic_map_pin
        android.graphics.Bitmap markerBitmap = vectorToBitmap(R.drawable.ic_map_pin, 56, 56);

        for (ClinicDto clinic : clinics) {
            if (clinic.getLatitude() == null || clinic.getLongitude() == null) continue;

            Point point = Point.fromLngLat(clinic.getLongitude(), clinic.getLatitude());
            PointAnnotationOptions opts = new PointAnnotationOptions()
                    .withPoint(point)
                    .withTextField(clinic.getName());

            if (markerBitmap != null) {
                opts.withIconImage(markerBitmap);
            }

            markerPoints.add(point);
            PointAnnotation annotation = pointAnnotationManager.create(opts);
            annotationClinicMap.put(annotation.getId(), clinic);
        }

        // Di chuyá»ƒn camera vá» trung tÃ¢m TP.HCM náº¿u chÆ°a cÃ³ vá»‹ trÃ­ ngÆ°á»i dÃ¹ng
        // Focus target clinic when opened from clinic_detail
        ClinicDto focusedClinic = null;
        if (targetClinicId != null) {
            for (ClinicDto c : clinics) {
                if (targetClinicId.equals(c.getId())) {
                    focusedClinic = c;
                    break;
                }
            }
        }

        if (focusedClinic != null && focusedClinic.getLatitude() != null && focusedClinic.getLongitude() != null) {
            showClinicCard(focusedClinic);
            flyTo(focusedClinic.getLatitude(), focusedClinic.getLongitude(), 15.0);
            if (autoDirections) {
                fetchDirections(userLat, userLng, focusedClinic.getLatitude(), focusedClinic.getLongitude(), focusedClinic);
            }
        } else if (!Double.isNaN(targetLat) && !Double.isNaN(targetLng)) {
            flyTo(targetLat, targetLng, 15.0);
        } else {
            fitMarkersInView(markerPoints);
        }
    }

    /**
     * Căn camera vừa khít tất cả marker đang hiển thị.
     * Mapbox tương đương LatLngBounds + animateCamera của Google Maps.
     */
    private void fitMarkersInView(List<Point> points) {
        if (mapView == null || points == null || points.isEmpty()) {
            if (!hasUserLocation) {
                flyTo(HCM_LAT, HCM_LNG, DEFAULT_ZOOM);
            }
            return;
        }

        // Chỉ có 1 marker thì zoom cố định, tránh cameraForCoordinates zoom quá sát
        if (points.size() == 1) {
            Point only = points.get(0);
            flyTo(only.latitude(), only.longitude(), 15.0);
            return;
        }

        try {
            EdgeInsets padding = new EdgeInsets(140.0, 80.0, 140.0, 80.0);
            CameraOptions camera = mapView.getMapboxMap()
                    .cameraForCoordinates(points, padding, null, null);

            if (camera != null) {
                MapAnimationOptions animOptions = new MapAnimationOptions.Builder()
                        .duration(800L)
                        .build();
                CameraAnimationsUtils.easeTo(mapView.getMapboxMap(), camera, animOptions);
            } else if (!hasUserLocation) {
                flyTo(HCM_LAT, HCM_LNG, DEFAULT_ZOOM);
            }
        } catch (Exception ignored) {
            if (!hasUserLocation) {
                flyTo(HCM_LAT, HCM_LNG, DEFAULT_ZOOM);
            }
        }
    }

    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    // Hiá»ƒn thá»‹ tháº» thÃ´ng tin phÃ²ng khÃ¡m á»Ÿ dÆ°á»›i cÃ¹ng
    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    private void showClinicCard(ClinicDto clinic) {
        selectedClinic = clinic;
        cardClinicInfo.setVisibility(View.VISIBLE);

        tvClinicName.setText(clinic.getName() != null ? clinic.getName() : "");
        tvClinicAddress.setText(clinic.getAddress() != null ? clinic.getAddress() : "");
        tvClinicRating.setText(String.format(java.util.Locale.US, "%.1f", clinic.getRating()));

        if (clinic.getDistanceKm() != null) {
            tvClinicDistance.setText(String.format(java.util.Locale.US, "%.1f km away", clinic.getDistanceKm()));
        } else {
            tvClinicDistance.setText("");
        }

        // Load áº£nh thumbnail báº±ng Glide
        if (clinic.getAvatarUrl() != null && !clinic.getAvatarUrl().isEmpty()) {
            Glide.with(this)
                    .load(ImageUtils.fullUrl(clinic.getAvatarUrl()))
                    .placeholder(R.drawable.bg_avatar_initials)
                    .error(R.drawable.bg_avatar_initials)
                    .centerCrop()
                    .into(imgClinicThumb);
        } else {
            imgClinicThumb.setImageResource(R.drawable.bg_avatar_initials);
        }

        // NÃºt View Details â†’ sang mÃ n hÃ¬nh chi tiáº¿t phÃ²ng khÃ¡m
        btnViewDetails.setOnClickListener(v -> {
            Bundle bundle = new Bundle();
            bundle.putString("clinicId", clinic.getId());
            try {
                Navigation.findNavController(requireView()).navigate(R.id.action_clinic_map_to_clinic_detail, bundle);
            } catch (Exception e) {
                Toast.makeText(requireContext(), "Unable to open clinic details", Toast.LENGTH_SHORT).show();
            }
        });

        // NÃºt Directions â†’ váº½ Ä‘Æ°á»ng Ä‘i hoáº·c má»Ÿ Google Maps
        btnDirections.setOnClickListener(v -> {
            if (clinic.getLatitude() != null && clinic.getLongitude() != null) {
                fetchDirections(userLat, userLng, clinic.getLatitude(), clinic.getLongitude(), clinic);
            }
        });
    }

    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    // Directions: gá»i Mapbox Directions API, váº½ polyline, offer Google Maps
    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    private void fetchDirections(double fromLat, double fromLng, double toLat, double toLng, ClinicDto clinic) {
        String mapboxToken = getString(R.string.mapbox_access_token);
        String url = String.format(java.util.Locale.US,
                "https://api.mapbox.com/directions/v5/mapbox/driving/%.6f,%.6f;%.6f,%.6f" +
                        "?access_token=%s&geometries=geojson&overview=full&steps=false",
                fromLng, fromLat, toLng, toLat, mapboxToken);

        Request request = new Request.Builder().url(url).get().build();
        httpClient.newCall(request).enqueue(new Callback() {
            @Override
            public void onFailure(@NonNull Call call, @NonNull IOException e) {
                // Fallback: má»Ÿ Google Maps khi khÃ´ng cÃ³ máº¡ng
                requireActivity().runOnUiThread(() -> openGoogleMaps(toLat, toLng, clinic.getName()));
            }

            @Override
            public void onResponse(@NonNull Call call, @NonNull Response response) throws IOException {
                if (!response.isSuccessful() || response.body() == null) {
                    requireActivity().runOnUiThread(() -> openGoogleMaps(toLat, toLng, clinic.getName()));
                    return;
                }
                String body = response.body().string();
                requireActivity().runOnUiThread(() -> {
                    try {
                        JSONObject json = new JSONObject(body);
                        JSONArray routes = json.optJSONArray("routes");
                        if (routes == null || routes.length() == 0) {
                            openGoogleMaps(toLat, toLng, clinic.getName());
                            return;
                        }
                        JSONObject route = routes.getJSONObject(0);
                        double durationSec = route.optDouble("duration", 0);
                        double distanceM   = route.optDouble("distance", 0);

                        // Láº¥y geometry coordinates
                        JSONObject geometry = route.getJSONObject("geometry");
                        JSONArray coords = geometry.getJSONArray("coordinates");
                        List<Point> points = new ArrayList<>();
                        for (int i = 0; i < coords.length(); i++) {
                            JSONArray coord = coords.getJSONArray(i);
                            double lng = coord.getDouble(0);
                            double lat = coord.getDouble(1);
                            points.add(Point.fromLngLat(lng, lat));
                        }

                        // Váº½ polyline lÃªn báº£n Ä‘á»“
                        drawRoute(points);

                        // Hiá»ƒn thá»‹ thÃ´ng tin khoáº£ng cÃ¡ch & thá»i gian
                        String info = String.format(java.util.Locale.US,
                                "%.1f km • ~%d min", distanceM / 1000, (int)(durationSec / 60));
                        Toast.makeText(requireContext(), info, Toast.LENGTH_LONG).show();

                    } catch (Exception ex) {
                        openGoogleMaps(toLat, toLng, clinic.getName());
                    }
                });
            }
        });
    }

    private void drawRoute(List<Point> points) {
        if (polylineAnnotationManager == null || points.isEmpty()) return;

        // XÃ³a route cÅ©
        polylineAnnotationManager.deleteAll();

        PolylineAnnotationOptions opts = new PolylineAnnotationOptions()
                .withPoints(points)
                .withLineColor("#4599CA")
                .withLineWidth(5.0)
                .withLineOpacity(0.9);

        polylineAnnotationManager.create(opts);
    }

    private void openGoogleMaps(double lat, double lng, String clinicName) {
        String query = clinicName != null ? Uri.encode(clinicName) : (lat + "," + lng);
        Uri gmmIntentUri = Uri.parse("geo:" + lat + "," + lng + "?q=" + query);
        Intent mapIntent = new Intent(Intent.ACTION_VIEW, gmmIntentUri);
        mapIntent.setPackage("com.google.android.apps.maps");
        if (mapIntent.resolveActivity(requireActivity().getPackageManager()) != null) {
            startActivity(mapIntent);
        } else {
            // Fallback: má»Ÿ trÃ¬nh duyá»‡t vá»›i Google Maps web
            Uri webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=" + lat + "," + lng);
            startActivity(new Intent(Intent.ACTION_VIEW, webUri));
        }
    }

    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    // Camera animation
    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    private void flyTo(double lat, double lng, double zoom) {
        CameraOptions camera = new CameraOptions.Builder()
                .center(Point.fromLngLat(lng, lat))
                .zoom(zoom)
                .build();
        MapAnimationOptions animOptions = new MapAnimationOptions.Builder()
                .duration(1000L)
                .build();
        CameraAnimationsUtils.flyTo(mapView.getMapboxMap(), camera, animOptions);
    }

    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    // Helper: chuyá»ƒn vector drawable sang Bitmap Ä‘á»ƒ dÃ¹ng lÃ m marker icon
    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    @Nullable
    private android.graphics.Bitmap vectorToBitmap(int drawableRes, int widthPx, int heightPx) {
        try {
            android.graphics.drawable.Drawable drawable =
                    androidx.appcompat.content.res.AppCompatResources.getDrawable(requireContext(), drawableRes);
            if (drawable == null) return null;
            android.graphics.Bitmap bmp = android.graphics.Bitmap.createBitmap(widthPx, heightPx,
                    android.graphics.Bitmap.Config.ARGB_8888);
            android.graphics.Canvas canvas = new android.graphics.Canvas(bmp);
            drawable.setBounds(0, 0, widthPx, heightPx);
            drawable.draw(canvas);
            return bmp;
        } catch (Exception e) {
            return null;
        }
    }

    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    // Quyá»n vá»‹ trÃ­ & Location Component
    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    private void requestLocationPermission() {
        if (ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED) {
            enableLocationComponent();
        } else {
            locationPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    private void enableLocationComponent() {
        try {
            LocationComponentPlugin locationPlugin = LocationComponentUtils.getLocationComponent(mapView);
            locationPlugin.updateSettings(settings -> {
                settings.setEnabled(true);
                settings.setPulsingEnabled(true);
                return null;
            });

            // Láº¯ng nghe vá»‹ trÃ­ ngÆ°á»i dÃ¹ng
            locationPlugin.addOnIndicatorPositionChangedListener(point -> {
                if (!hasUserLocation) {
                    hasUserLocation = true;
                    userLat = point.latitude();
                    userLng = point.longitude();
                    // Bay tá»›i vá»‹ trÃ­ ngÆ°á»i dÃ¹ng láº§n Ä‘áº§u
                    flyTo(userLat, userLng, 14.0);
                    // Táº£i láº¡i clinic theo vá»‹ trÃ­ thá»±c
                    fetchAndPlaceClinics();
                } else {
                    userLat = point.latitude();
                    userLng = point.longitude();
                }
            });
        } catch (Exception e) {
            // Quyá»n bá»‹ tá»« chá»‘i hoáº·c lá»—i Location component â€” bá» qua
        }
    }

    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€
    // Lifecycle: MapView cáº§n onStart/onStop/onLowMemory/onDestroy
    // â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€â”€

    @Override
    public void onStart() {
        super.onStart();
        mapView.onStart();
    }

    @Override
    public void onStop() {
        super.onStop();
        mapView.onStop();
    }

    @Override
    public void onLowMemory() {
        super.onLowMemory();
        mapView.onLowMemory();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        mapView.onDestroy();
    }
}

