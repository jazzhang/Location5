package com.example.location5;


import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import com.google.android.material.tabs.TabLayout;
import androidx.core.content.ContextCompat;
import androidx.core.widget.ImageViewCompat;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.text.Spannable;
import android.text.SpannableString;
import android.text.style.ImageSpan;

import android.location.GnssMeasurement;
import android.location.GnssMeasurementsEvent;
import android.location.GnssStatus;

import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Bundle;

import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.ListView;
import android.widget.SimpleAdapter;
import android.widget.TextView;
import android.widget.Toast;
import android.location.GnssMeasurement;
import android.location.GnssMeasurementsEvent;
import android.location.GnssStatus;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import static com.example.location5.R.id.latitude_value;
public class MainActivity extends AppCompatActivity {

    public LocationManager locationManager;
    public ListView listView;
    public long exitTime = 0;     // double click to exit
    public TextView latitude;
    public TextView longtitude;
    public TextView altitude;
	public TextView speed;
    public TextView TTFF;
    public TextView inused_total;
    public boolean isrunning = false;
    public String Start_mode = "Cold Start";

    public ListView SVinfo_listView;
    public ArrayList<Map<String, Object>> svData = new ArrayList<Map<String, Object>>();
    public SimpleAdapter adapter;

    public SkyPlotView skyPlotView;
    public TextView satUsCount;
    public TextView satRuCount;
    public TextView satCnCount;
    public TextView satEuCount;
    public TextView wgs84Value;
    public View listPage;
    public View skyPage;

    private SensorManager sensorManager;
    private boolean compassRegistered = false;

    private final SensorEventListener compassListener = new SensorEventListener() {
        private final float[] rotationMatrix = new float[9];
        private final float[] orientation = new float[3];

        @Override
        public void onSensorChanged(SensorEvent event) {
            if (event.sensor.getType() == Sensor.TYPE_ROTATION_VECTOR) {
                SensorManager.getRotationMatrixFromVector(rotationMatrix, event.values);
                SensorManager.getOrientation(rotationMatrix, orientation);
                float azimuth = (float) Math.toDegrees(orientation[0]);
                if (azimuth < 0) azimuth += 360f;
                skyPlotView.setAzimuth(azimuth);
            }
        }

        @Override
        public void onAccuracyChanged(Sensor sensor, int accuracy) {
        }
    };

    private void registerCompass() {
        if (sensorManager == null || compassRegistered) return;
        Sensor rotationSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR);
        if (rotationSensor != null) {
            sensorManager.registerListener(compassListener, rotationSensor, SensorManager.SENSOR_DELAY_UI);
            compassRegistered = true;
        }
    }

    private void unregisterCompass() {
        if (sensorManager == null || !compassRegistered) return;
        sensorManager.unregisterListener(compassListener);
        compassRegistered = false;
    }

    public FileOutputStream fw = null;
    public String logpath = "/sdcard/gps_nmea_log";
    private int MY_PERMISSIONS_REQUEST_ACCESS_FINE_LOCATION;
    private int MY_PERMISSIONS_REQUEST_WRITE_EXTERNAL_STORAGE;

    private static String[] PERMISSIONS_list = {"android.permission.ACCESS_FINE_LOCATION",
            "android.permission.ACCESS_COARSE_LOCATION",
            "android.permission.WRITE_EXTERNAL_STORAGE"};

    private SpannableString iconSpannable(int resId, int height) {
        Drawable drawable = ContextCompat.getDrawable(this, resId);
        if (drawable == null || height <= 0) {
            return new SpannableString("");
        }
        int intrinsicHeight = drawable.getIntrinsicHeight();
        int intrinsicWidth = drawable.getIntrinsicWidth();
        int width = intrinsicHeight > 0 ? height * intrinsicWidth / intrinsicHeight : height;
        drawable.setTint(Color.RED);
        drawable.setBounds(0, 0, width, height);
        SpannableString spannable = new SpannableString(" ");
        spannable.setSpan(new ImageSpan(drawable, ImageSpan.ALIGN_CENTER),
                0, 1, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE);
        return spannable;
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        setContentView(R.layout.activity_main);
        requestPermissions(PERMISSIONS_list);

        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        locationManager = (LocationManager) this.getSystemService(Context.LOCATION_SERVICE);
        sensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);


        latitude = (TextView) findViewById(latitude_value);
        longtitude = (TextView) findViewById(R.id.longtitude_value);
        altitude = (TextView) findViewById(R.id.altitude_value);
        TTFF = (TextView) findViewById(R.id.TTFF_value);
        inused_total = (TextView) findViewById(R.id.inused_total);
        speed =  (TextView) findViewById(R.id.speed);

        SetGnssstatus();
        // set the list view
        SVinfo_listView = (ListView) findViewById(R.id.listview);
        Map<String, Object> item = new HashMap<String, Object>();

        item.put("flag", R.mipmap.ic_notification);
        item.put("prn", "PRN");
        item.put("snr", "SNR");
        item.put("band", "BAND");
        item.put("el", "");
        item.put("az", "");
        item.put("alm", "Alm");
        item.put("eph", "Eph");
        item.put("used_in_fix", R.mipmap.ic_selected);
        svData.add(item);

        adapter = new SimpleAdapter(
                this,
                svData,
                R.layout.list_item,
                new String[]{"prn", "snr", "band","el", "az", "alm","eph","flag", "used_in_fix"},
                new int[]{R.id.prn, R.id.snr, R.id.band, R.id.el, R.id.az, R.id.alm, R.id.eph, R.id.flag, R.id.used_in_fix}) {
            @Override
            public View getView(int position, View convertView, ViewGroup parent) {
                View view = super.getView(position, convertView, parent);
                TextView elView = (TextView) view.findViewById(R.id.el);
                TextView azView = (TextView) view.findViewById(R.id.az);
                TextView almView = (TextView) view.findViewById(R.id.alm);
                ImageView usedView = (ImageView) view.findViewById(R.id.used_in_fix);
                // Scale the used-in-fix checkmark to the same height as the header
                // azimuth/elevation icons, in both the header row and data rows.
                int iconHeight = Math.round(elView.getTextSize());
                ViewGroup.LayoutParams usedParams = usedView.getLayoutParams();
                if (usedParams != null && usedParams.height > iconHeight) {
                    int pad = (usedParams.height - iconHeight) / 2;
                    usedView.setPadding(pad, pad, pad, pad);
                } else {
                    usedView.setPadding(0, 0, 0, 0);
                }
                if (position == 0) {
                    int height = iconHeight;
                    elView.setGravity(Gravity.CENTER);
                    azView.setGravity(Gravity.CENTER);
                    almView.setGravity(Gravity.NO_GRAVITY);
                    elView.setText(iconSpannable(R.mipmap.ic_elevation, height));
                    azView.setText(iconSpannable(R.mipmap.ic_azimuth, height));
                    ImageViewCompat.setImageTintList(usedView, ColorStateList.valueOf(Color.RED));
                } else {
                    elView.setGravity(Gravity.NO_GRAVITY);
                    azView.setGravity(Gravity.NO_GRAVITY);
                    almView.setGravity(Gravity.NO_GRAVITY);
                    ImageViewCompat.setImageTintList(usedView, null);
                }
                return view;
            }
        };
        SVinfo_listView.setAdapter(adapter);

        listPage = findViewById(R.id.list_page);
        skyPage = findViewById(R.id.sky_page);
        skyPlotView = findViewById(R.id.sky_plot);
        satUsCount = (TextView) findViewById(R.id.sat_us_count);
        satRuCount = (TextView) findViewById(R.id.sat_ru_count);
        satCnCount = (TextView) findViewById(R.id.sat_cn_count);
        satEuCount = (TextView) findViewById(R.id.sat_eu_count);
        wgs84Value = (TextView) findViewById(R.id.wgs84_value);

        TabLayout tabs = findViewById(R.id.tabs);
        tabs.addTab(tabs.newTab().setText("卫星列表"));
        tabs.addTab(tabs.newTab().setText("天空图"));
        tabs.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                boolean showSky = tab.getPosition() == 1;
                listPage.setVisibility(showSky ? View.GONE : View.VISIBLE);
                skyPage.setVisibility(showSky ? View.VISIBLE : View.GONE);
                if (showSky) registerCompass();
                else unregisterCompass();
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {
            }

            @Override
            public void onTabReselected(TabLayout.Tab tab) {
            }
        });
    }

    private String formatDMS(double value, boolean latitude) {
        int deg = (int) Math.floor(Math.abs(value));
        double min = (Math.abs(value) - deg) * 60.0;
        char hemi = latitude ? (value >= 0 ? 'N' : 'S') : (value >= 0 ? 'E' : 'W');
        return String.format(Locale.US, "%d°%.4f'%c", deg, min, hemi);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (skyPage != null && skyPage.getVisibility() == View.VISIBLE) {
            registerCompass();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        unregisterCompass();
    }


    //private class TestLocationListener implements LocationListener {
    private LocationListener locationListener = new LocationListener() {
        @Override
        public void onLocationChanged(Location location) {
            //
            System.out.println("===>" + location.getLongitude() + "|" + location.getLatitude());
            latitude.setText(Double.toString(location.getLatitude()));
            longtitude.setText(Double.toString(location.getLongitude()));
			
            //altitude.setText(Double.toString(location.getAltitude()));
            altitude.setText(String.format(Locale.US, "%.6f", location.getAltitude()));
            speed.setText(Float.toString(location.getSpeed()));		//add this for speed info
            wgs84Value.setText(formatDMS(location.getLatitude(), true) + "  "
                    + formatDMS(location.getLongitude(), false));
            //textView_position.setText("Long :" + location.getLongitude() + "\n" + "Lat  :" + location.getLatitude()
            //        + "\n" + "Alti :" + location.getAltitude());
        }

        @Override
        public void onProviderDisabled(String providmer) {
            //?????????
        }

        @Override
        public void onProviderEnabled(String provider) {
            //?????????
        }

        @Override
        public void onStatusChanged(String provider, int status, Bundle arg2) {
        }

    };
    /*this interface is new from level24 */
    private GnssStatus.Callback mgnsslistner = new GnssStatus.Callback() {

        @Override
        public void onFirstFix(int ttffMillis) {
            System.out.println("==> ttf is " + (double) ttffMillis / 1000);
            Double t1 = (double) ttffMillis / 1000;
            TTFF.setText(Double.toString(t1));
        }

        @Override
        public void onSatelliteStatusChanged(GnssStatus status) {
            if (status != null) {
                svData.clear();
                Map<String, Object> item1 = new HashMap<String, Object>();

                item1.put("flag", R.mipmap.ic_notification);
                item1.put("prn", "PRN");
                item1.put("snr", "SNR");
                item1.put("band", "BAND");
                item1.put("el", "");
                item1.put("az", "");
                item1.put("alm", "Alm");
                item1.put("eph", "Eph");
                item1.put("used_in_fix", R.mipmap.ic_selected);

                svData.add(item1);

                int SV_total = status.getSatelliteCount();
                int in_used = 0;
                ArrayList<SkyPlotView.Satellite> skySats = new ArrayList<SkyPlotView.Satellite>();
                int countUs = 0, countRu = 0, countCn = 0, countEu = 0;
                for (int i = 0; i < SV_total; i++) {
                    Map<String, Object> item = new HashMap<String, Object>();
                    //item.put("prn", Integer.toString(status.getSvid(i)));   //prn
                    item.put("snr", Float.toString(status.getCn0DbHz(i)));
                    item.put("el", String.format("%.0f", status.getElevationDegrees(i)) + "°");
                    item.put("az", String.format("%.0f", status.getAzimuthDegrees(i)) + "°");
                    //item.put("used_in_fix", Boolean.toString(status.usedInFix(i)));
                    boolean used1 = status.usedInFix(i);
                    if (used1) {
                        item.put("used_in_fix", R.mipmap.ic_selected);
                        in_used++;
                    } else {
                        item.put("used_in_fix", R.mipmap.ic_infoloc_close);
                    }
                    boolean has_alm = status.hasAlmanacData(i);
                    if (has_alm) {
                        item.put("alm", " √");
                    } else {
                        item.put("alm", " -");
                    }
                    boolean has_eph = status.hasEphemerisData(i);
                    if (has_eph) {
                        item.put("eph", " √");
                    } else {
                        item.put("eph", " -");
                    }
                    int temp = status.getConstellationType(i);
                    // Sky plot only shows satellites actually used in the fix
                    if (used1) {
                        skySats.add(new SkyPlotView.Satellite(temp,
                                status.getAzimuthDegrees(i), status.getElevationDegrees(i),
                                status.getCn0DbHz(i), used1));
                    }
                    if (temp == 1) countUs++;
                    else if (temp == 3) countRu++;
                    else if (temp == 5) countCn++;
                    else if (temp == 6) countEu++;
                    //System.out.println("<<<<<<<<<<<<<<<<<<<<<<");
                    //System.out.println(Float.toString(status.getCarrierFrequencyHz(i)/1000000));
                    //System.out.println("<<<<<<<<<<<<<<<<<<<<<<");
                    item.put("band", Float.toString(status.getCarrierFrequencyHz(i)/1000000));
                    if (temp == 0) {
                        //item.put("flag", "unknow");
                        item.put("flag", R.mipmap.satellite_xx);
                        item.put("prn", Integer.toString(status.getSvid(i)));
                    } else if (temp == 1) {
                        //item.put("flag", "Gps");
                        item.put("flag", R.mipmap.satellite_us);
                        item.put("prn", Integer.toString(status.getSvid(i)));   //prn
                    } else if (temp == 2) {
                        // item.put("flag", "Sbas");
                        item.put("flag", R.mipmap.satellite_sbas);
                        item.put("prn", Integer.toString(status.getSvid(i)));
                        //between 120~138
                    } else if (temp == 3) {
                        //item.put("flag", "Glo");
                        item.put("flag", R.mipmap.satellite_ru);
                        item.put("prn", Integer.toString(status.getSvid(i) + 64));   //prn
                        //svid between 64~88
                    } else if (temp == 4) {
                        //item.put("flag", "Qzss");
                        item.put("flag", R.mipmap.satellite_jp);
                        item.put("prn", Integer.toString(status.getSvid(i)));
                    } else if (temp == 5) {
                        //item.put("flag", "Bds");
                        item.put("flag", R.mipmap.satellite_cn);
                        item.put("prn", Integer.toString(status.getSvid(i) + 200));   //prn
                        //svid between 201~237
                    } else if (temp == 6) {//GAL
                        item.put("flag", R.mipmap.satellite_eu);
                        item.put("prn", Integer.toString(status.getSvid(i) + 300));   //prn
                        //svid betwwen 301~336
                    } else if (temp == 7) {//IRNSS
                        item.put("flag", R.mipmap.satellite_in);
                        item.put("prn", Integer.toString(status.getSvid(i) + 400));   //prn
                        //svid betwwen 301~336
                    } else {
                        item.put("flag", R.mipmap.satellite_xx);
                        item.put("prn", Integer.toString(status.getSvid(i)));   //prn

                    }
                    svData.add(item);
                }
                adapter.notifyDataSetChanged();
                //update inused/total in UI
                inused_total.setText(Integer.toString(in_used) + "/" + Integer.toString(SV_total));
                skyPlotView.setSatellites(skySats);
                satUsCount.setText(Integer.toString(countUs));
                satRuCount.setText(Integer.toString(countRu));
                satCnCount.setText(Integer.toString(countCn));
                satEuCount.setText(Integer.toString(countEu));

            }
        }
    };

    private void SetGnssstatus() {
        this.latitude.setText("0");
        this.longtitude.setText("0");
        this.altitude.setText("0");
        this.TTFF.setText("0");
        this.inused_total.setText("0/0");
        this.speed.setText("0");
        if (skyPlotView != null) {
            skyPlotView.setSatellites(new ArrayList<SkyPlotView.Satellite>());
            satUsCount.setText("0");
            satRuCount.setText("0");
            satCnCount.setText("0");
            satEuCount.setText("0");
            wgs84Value.setText("--");
        }
    }

    private GnssMeasurementsEvent.Callback eventlister = new GnssMeasurementsEvent.Callback() {
        @Override
        public void onGnssMeasurementsReceived(GnssMeasurementsEvent eventArgs) {
            System.out.println("===> in event callback function feature");
            Iterator<GnssMeasurement> iterator = eventArgs.getMeasurements()
                    .iterator();
            while (iterator.hasNext()) {
                GnssMeasurement gmeasurement = iterator.next();
                System.out.println("===>sv= " + gmeasurement.getSvid() + "|CN0=" + gmeasurement.getCn0DbHz());
            }
            System.out.println("====================================================");
        }

        @Override
        public void onStatusChanged(int status) {
            System.out.println("====>event status changed");
            super.onStatusChanged(status);
        }
    };


    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_BACK && event.getAction() == KeyEvent.ACTION_DOWN) {
            if ((System.currentTimeMillis() - exitTime) > 2000) {
                Toast.makeText(getApplicationContext(), "再按一次退出程序", Toast.LENGTH_SHORT).show();
                exitTime = System.currentTimeMillis();
            } else {
                finish();
                System.exit(0);
            }
            return true;

        }

        return super.onKeyDown(keyCode, event);
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        // Inflate the menu; this adds items to the action bar if it is present.
        getMenuInflater().inflate(R.menu.main, menu);
        return true;

    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        switch (item.getItemId()) {
            case R.id.start:
                locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, locationListener);
                locationManager.registerGnssStatusCallback(mgnsslistner);
                locationManager.registerGnssMeasurementsCallback(eventlister);
                Toast.makeText(getApplicationContext(), "Start to Fix", Toast.LENGTH_SHORT).show();
                System.out.println("====>Start\n");
                SetGnssstatus();
                //start_log();
                // Here we might start a background refresh task
                return true;

            case R.id.stop:
                // Here we might call LocationManager.requestLocationUpdates()
                locationManager.unregisterGnssMeasurementsCallback(eventlister);
                locationManager.unregisterGnssStatusCallback(mgnsslistner);
                locationManager.removeUpdates(locationListener);
                Toast.makeText(getApplicationContext(), "End to Fix", Toast.LENGTH_SHORT).show();
                System.out.println("====>end\n");
                //stop_log();
                return true;

            case R.id.clear_aiding_data:
                System.out.println("====>need to implement here\n");
                Bundle extras = new Bundle();
                extras.putBoolean("all", true);
                if (locationManager.sendExtraCommand("gps", "delete_aiding_data", extras)) {
                    System.out.println("==>Delete aiding data");
                    Toast.makeText(getApplicationContext(), "Del Aid Data", Toast.LENGTH_SHORT).show();
                } else {
                    Toast.makeText(getApplicationContext(), "Del Aid Failed", Toast.LENGTH_SHORT).show();
                }
                return true;
            case R.id.about:
                Toast.makeText(getApplicationContext(), "Released under GPL licence,the phone should be Android api 26 or later ", Toast.LENGTH_SHORT).show();
                return true;
        }
        return super.onOptionsItemSelected(item);
    }

    public void stop_log() {
        if (fw != null)
            try {
                fw.close();
            } catch (IOException e) {
                // TODO Auto-generated catch block
                e.printStackTrace();
            }
    }

    public void start_log() {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd-hh-mm-ss");
        String nowTime = format.format(new Date());
        File logfilepath;
        logfilepath = new File(logpath);
        logfilepath = new File(logpath);
        if (!logfilepath.exists()) {
            logfilepath.mkdirs();
        }
        File nmea_file = new File(logpath, "nmea_"
                + nowTime + ".txt"); // /create log file
        if (!nmea_file.exists()) {
            try {
                nmea_file.createNewFile();
            } catch (IOException e) {
                // TODO Auto-generated catch block
                e.printStackTrace();
            }
        }
        try {
            fw = new FileOutputStream(nmea_file);
        } catch (FileNotFoundException e1) {
            e1.printStackTrace();
        }
    }
    private void requestPermissions(String[] PERMISSIONS_list) {
        if (ActivityCompat.shouldShowRequestPermissionRationale(this, "android.permission.ACCESS_FINE_LOCATION")
                || ActivityCompat.shouldShowRequestPermissionRationale(this, "android.permission.ACCESS_COARSE_LOCATION")
                || ActivityCompat.shouldShowRequestPermissionRationale(this, "android.permission.WRITE_EXTERNAL_STORAGE")) {
            Log.e("DEBUG_TAG", "shouldShowRequestPermissionRationale");
            return;
        }
        Log.i("DEBUG_TAG", "requestPermissions!");
        ActivityCompat.requestPermissions(this, PERMISSIONS_list, 1);
    }


}