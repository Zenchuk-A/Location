package com.example.andrey.location;

import android.Manifest;
import android.app.Activity;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.ContentResolver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.net.Uri;
import android.os.Binder;
import android.os.Bundle;
import android.os.IBinder;
import android.preference.PreferenceManager;
import androidx.annotation.Nullable;
import android.telephony.SmsManager;
import android.telephony.SmsMessage;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.app.ActivityCompat;

import java.util.Date;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public class MyGPService extends Service {
    LocationManager locationManager;
    Location myGPS = null;
    private final IBinder mBinder = new LocalBinder();

    public class LocalBinder extends Binder {
        MyGPService getService() {
            return MyGPService.this;
        }
    }

    public MyGPService() {
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return mBinder;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
        if(locationManager != null)
            Toast.makeText(this, "myGPS created",Toast.LENGTH_LONG).show();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        try {
            if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED &&
                    ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {

                // Создаем уведомление для пользователя
                Toast.makeText(this, "Please grant location permissions in app settings", Toast.LENGTH_LONG).show();

                // Можно также отправить broadcast для активации Activity с запросом разрешений
                Intent permissionIntent = new Intent("REQUEST_LOCATION_PERMISSION");
                sendBroadcast(permissionIntent);

                stopSelf();
                return START_NOT_STICKY;
            }

            // Если разрешения есть - запускаем обновления локации
            locationManager.requestLocationUpdates(LocationManager.GPS_PROVIDER, 10000, 10, locationListener);
            locationManager.requestLocationUpdates(LocationManager.NETWORK_PROVIDER, 10000, 10, locationListener);
            Toast.makeText(this, "myGPS started", Toast.LENGTH_LONG).show();
            regReceiver();

        } catch (Exception e) {
            Toast.makeText(this, "myGPS error: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
        return START_STICKY; // Или super.onStartCommand(intent, flags, startId)
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        Toast.makeText(this, "myGPS stop",Toast.LENGTH_LONG).show();
    }

    private LocationListener locationListener = new LocationListener() {

        @Override
        public void onLocationChanged(@NonNull Location location) {
            fixLocation(location);
        }

        @Override
        public void onStatusChanged(String provider, int status, Bundle extras) {
        }

        @Override
        public void onProviderEnabled(@NonNull String provider) {
            if (ActivityCompat.checkSelfPermission(MyGPService.this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED && ActivityCompat.checkSelfPermission(MyGPService.this, Manifest.permission.ACCESS_COARSE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
                // TODO: Consider calling
                //    ActivityCompat#requestPermissions
                // here to request the missing permissions, and then overriding
                //   public void onRequestPermissionsResult(int requestCode, String[] permissions,
                //                                          int[] grantResults)
                // to handle the case where the user grants the permission. See the documentation
                // for ActivityCompat#requestPermissions for more details.
                return;
            }
            fixLocation(locationManager.getLastKnownLocation(provider));
        }
        @Override
        public void onProviderDisabled(@NonNull String provider) {
        }
    };

    private void regReceiver() {
        IntentFilter myIF = new IntentFilter();
        myIF.setPriority(999);
        myIF.addAction("android.provider.Telephony.SMS_RECEIVED");

        BroadcastReceiver myBR = new SMSMonitor();
        registerReceiver( myBR, myIF);
    }

    private void fixLocation(Location location) {
        if (location == null) {
            Toast.makeText(this, "null Location",Toast.LENGTH_LONG).show();
            return;
        } else {
            if (myGPS != null) {
                if ((new Date(location.getTime())).after(new Date(myGPS.getTime()))) {
                    myGPS = location;
                    Toast.makeText(this, "Location updated",Toast.LENGTH_LONG).show();
                }
            } else {
                myGPS = location;
                Toast.makeText(this, "Location setup",Toast.LENGTH_LONG).show();
            }
        }
    }

    public class SMSMonitor extends BroadcastReceiver {

        @Override
        public void onReceive(Context context, Intent intent)
        {
            //if ((intent.getAction().equals("android.provider.Telephony.SMS_RECEIVED")) ||
            //    (intent.getAction().equals("android.provider.Telephony.SMS_DELIVER"))) {
                Bundle bundle = intent.getExtras();
                SmsMessage[] msgs = null;
                String phoneNo = "";
                String message = "";

                SharedPreferences prefs = getSharedPreferences(getPackageName() + "_preferences", MODE_PRIVATE);

                String qGPG = prefs.getString("editTextPref","WAY?");
                String outMessage = "";
                if (bundle != null) {
                    Object[] pdus = (Object[]) bundle.get("pdus");
                    msgs = new SmsMessage[pdus.length];
                    for (int i = 0; i < msgs.length; i++) {
                        msgs[i] = SmsMessage.createFromPdu((byte[]) pdus[i]);
                        if(phoneNo =="") phoneNo += msgs[i].getOriginatingAddress();
                        message += msgs[i].getMessageBody().toString();
                    }

                    if(message.equals(qGPG)) {
                        if(myGPS != null) {
                            outMessage = formatLocation(myGPS);
                            //*** >> ***************************************************************
                            String SENT = "SMS_SENT";
                            String DELIVERED = "SMS_DELIVERED";

                            PendingIntent sentPI = PendingIntent.getBroadcast(context, 0,
                                    new Intent(SENT), 0);

                            PendingIntent deliveredPI = PendingIntent.getBroadcast(context, 0,
                                    new Intent(DELIVERED), 0);

                            //---when the SMS has been sent---
                            registerReceiver(new BroadcastReceiver(){
                                @Override
                                public void onReceive(Context arg0, Intent arg1) {
                                    switch (getResultCode())
                                    {
                                        case Activity.RESULT_OK:
                                            Toast.makeText(getBaseContext(), "SMS sent",
                                                    Toast.LENGTH_SHORT).show();
                                            break;
                                        case SmsManager.RESULT_ERROR_GENERIC_FAILURE:
                                            Toast.makeText(getBaseContext(), "Generic failure",
                                                    Toast.LENGTH_SHORT).show();
                                            break;
                                        case SmsManager.RESULT_ERROR_NO_SERVICE:
                                            Toast.makeText(getBaseContext(), "No service",
                                                    Toast.LENGTH_SHORT).show();
                                            break;
                                        case SmsManager.RESULT_ERROR_NULL_PDU:
                                            Toast.makeText(getBaseContext(), "Null PDU",
                                                    Toast.LENGTH_SHORT).show();
                                            break;
                                        case SmsManager.RESULT_ERROR_RADIO_OFF:
                                            Toast.makeText(getBaseContext(), "Radio off",
                                                    Toast.LENGTH_SHORT).show();
                                            break;
                                    }
                                }
                            }, new IntentFilter(SENT));

                            //---when the SMS has been delivered---
                            registerReceiver(new BroadcastReceiver(){
                                @Override
                                public void onReceive(Context arg0, Intent arg1) {
                                    switch (getResultCode())
                                    {
                                        case Activity.RESULT_OK:
                                            Toast.makeText(getBaseContext(), "SMS delivered",
                                                    Toast.LENGTH_SHORT).show();
                                            boolean canWriteSms = false;
                                            if(!SmsWriteOpUtil.isWriteEnabled(getApplicationContext())) {
                                                canWriteSms = SmsWriteOpUtil.setWriteEnabled(getApplicationContext(), true);
                                            } else {
                                                canWriteSms = true;
                                            }

                                            //if(canWriteSms) {
                                            //    outTestString.setText("Можем удалять СМС");
                                            //} else {
                                            //    outTestString.setText("Лажа с удалением СМС");
                                            //}
                                            if(canWriteSms) {
                                                try {
                                                    //outTestString.setText("");
                                                    // Create Inbox box URI
                                                    Uri deleteURI = Uri.parse("content://sms");
                                                    // List required columns
                                                    String[] reqCols = new String[]{"_id", "address", "body", "read", "status", "type"};
                                                    // Get Content Resolver object, which will deal with Content Provider
                                                    ContentResolver cr = getContentResolver();
                                                    // Fetch Inbox SMS Message from Built-in Content Provider
                                                    Cursor c = cr.query(deleteURI, reqCols, null, null, null);
                                                    if (c != null)
                                                        if (c.moveToFirst()) {
                                                            do {
                                                                String smsId = c.getString(0);
                                                                String address = c.getString(1);
                                                                String body = c.getString(2);
                                                                String read = c.getString(3);
                                                                String status = c.getString(4);
                                                                String type = c.getString(5);
                                                                SharedPreferences prefs = PreferenceManager
                                                                        .getDefaultSharedPreferences(getBaseContext());
                                                                String qGPG = prefs.getString("editTextPref","WAY?");
                                                                boolean inMess = (type.equals("1") && body.equals(qGPG));
                                                                boolean outMess = (type.equals("2") && (body.indexOf("Coordinates: lat =") >= 0));
                                                                if (inMess || outMess) {
                                                                    getContentResolver().delete(Uri.parse("content://sms/" + smsId),
                                                                            null, null);
                                                                }
                                                            } while (c.moveToNext());
                                                        }
                                                } catch (Exception e) {
                                                }
                                            }
                                            break;
                                        case Activity.RESULT_CANCELED:
                                            Toast.makeText(getBaseContext(), "SMS not delivered",
                                                    Toast.LENGTH_SHORT).show();
                                            break;
                                    }
                                }
                            }, new IntentFilter(DELIVERED));
                            //*** << ***************************************************************
                            SmsManager sms = SmsManager.getDefault();
                            sms.sendTextMessage(phoneNo, null, outMessage, sentPI, deliveredPI);
                        }
                        /*** >> *******************************************************************
                        boolean canWriteSms = false;
                        if(!SmsWriteOpUtil.isWriteEnabled(getApplicationContext())) {
                            canWriteSms = SmsWriteOpUtil.setWriteEnabled(getApplicationContext(), true);
                        } else {
                            canWriteSms = true;
                        }

                        //if(canWriteSms) {
                        //    outTestString.setText("Можем удалять СМС");
                        //} else {
                        //    outTestString.setText("Лажа с удалением СМС");
                        //}
                        if(canWriteSms) {
                            try {
                                //outTestString.setText("");
                                // Create Inbox box URI
                                Uri deleteURI = Uri.parse("content://sms");
                                // List required columns
                                String[] reqCols = new String[]{"_id", "address", "body", "read", "status", "type"};
                                // Get Content Resolver object, which will deal with Content Provider
                                ContentResolver cr = getContentResolver();
                                // Fetch Inbox SMS Message from Built-in Content Provider
                                Cursor c = cr.query(deleteURI, reqCols, null, null, null);
                                if (c != null)
                                    if (c.moveToFirst()) {
                                        do {
                                            String smsId = c.getString(0);
                                            String address = c.getString(1);
                                            String body = c.getString(2);
                                            String read = c.getString(3);
                                            String status = c.getString(4);
                                            String type = c.getString(5);
                                            boolean inMess = (type.equals("1") && body.equals("WAY?"));
                                            boolean outMess = (type.equals("2") && (body.indexOf("Coordinates: lat =") >= 0));
                                            if (inMess || outMess) {
                                                getContentResolver().delete(Uri.parse("content://sms/" + smsId),
                                                        null, null);
                                            }
                                        } while (c.moveToNext());
                                    }
                            } catch (Exception e) {
                            }
                        }
                        //*** << *******************************************************************/
                    }
                }
            //}
        }

        private String formatLocation(Location location) {
            if (location == null) {
                return "no location";
            } else {
                return String.format(Locale.ENGLISH,
                        " Coordinates: lat = %1$.6f, lon = %2$.6f, time = %3$tF %3$tT",
                        location.getLatitude(), location.getLongitude(), new Date(
                                location.getTime())) +
                        "\n" + String.format(Locale.ENGLISH,
                        "https://www.google.ru/maps/@%1$.6f,%2$.6f,20z",
                        location.getLatitude(), location.getLongitude());
            }
        }

    }
}
