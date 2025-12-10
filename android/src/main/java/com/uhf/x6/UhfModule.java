package com.uhf.x6;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.os.Handler;
import android.os.Looper;

import com.facebook.react.bridge.Arguments;
import com.facebook.react.bridge.Promise;
import com.facebook.react.bridge.ReactApplicationContext;
import com.facebook.react.bridge.ReactContextBaseJavaModule;
import com.facebook.react.bridge.ReactMethod;
import com.facebook.react.bridge.WritableMap;
import com.facebook.react.modules.core.DeviceEventManagerModule;

import com.handheld.uhfr.UHFRManager;
import com.uhf.api.cls.Reader;
import cn.pda.serialport.Tools;

public class UhfModule extends ReactContextBaseJavaModule {
    private UHFRManager mUhfrManager;
    private final ReactApplicationContext reactContext;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private boolean keyUpFlag = true; // Initialize the flag

    public UhfModule(ReactApplicationContext reactContext) {
        super(reactContext);
        this.reactContext = reactContext;

        IntentFilter filter = new IntentFilter();
        filter.addAction("android.rfid.FUN_KEY");
        getReactApplicationContext().registerReceiver(keyReceiver, filter);
    }

    @Override
    public String getName() {
        return "UhfModule";
    }

    @ReactMethod
    public void init(Promise promise) {
        try {
            mUhfrManager = UHFRManager.getInstance();
            // If vendor requires explicit open/init, do it here.
            promise.resolve(null);
        } catch (Exception e) {
            promise.reject("INIT_ERROR", e);
        }
    }

    @ReactMethod
    public void startScan(Promise promise) {
        if (mUhfrManager == null) {
            promise.reject("NO_MANAGER", "UHFRManager not initialized");
            return;
        }
        new Thread(() -> {
            try {
                byte[] readBytes = new byte[12];
                byte[] accessBytes = Tools.HexString2Bytes("00000000");
                Reader.READER_ERR er = mUhfrManager.getTagData(1,2,6,readBytes,accessBytes,(short)1000);
                if (er == Reader.READER_ERR.MT_OK_ERR) {
                    final String hexValue = Tools.Bytes2HexString(readBytes, readBytes.length);
                    mainHandler.post(() -> {
                        WritableMap mapForPromise = Arguments.createMap();
                        mapForPromise.putString("rawHex", hexValue);
                        promise.resolve(mapForPromise);

                        WritableMap mapForEvent = Arguments.createMap();
                        mapForEvent.putString("rawHex", hexValue);
                        sendEvent("ClickScan", mapForEvent);

                        // Play scan sound using SoundPoolMgr when tag is found
                        try {
                            SoundPoolMgr.getInstance(reactContext).play(2);
                        } catch (Exception ignored) {}
                    });
                } else {
                    mainHandler.post(() -> promise.reject("READ_FAIL", er.toString()));
                }
            } catch (Exception e) {
                mainHandler.post(() -> promise.reject("READ_EXCEPTION", e));
            }
        }).start();
    }

    @ReactMethod
    public void startInventory(Promise promise) {
        // Implement continuous inventory if supported by vendor SDK.
        try {
            // placeholder: start any async inventory process and emit events
            promise.resolve(null);
        } catch (Exception e) {
            promise.reject("INVENTORY_ERROR", e);
        }
    }

    @ReactMethod
    public void stopInventory(Promise promise) {
        try {
            // placeholder: stop inventory
            promise.resolve(null);
        } catch (Exception e) {
            promise.reject("STOP_ERROR", e);
        }
    }

    @ReactMethod
    public void setPower(int power, Promise promise) {
        try {
            if (mUhfrManager == null) {
                promise.reject("NO_MANAGER", "UHFRManager not initialized");
                return;
            }
            // Replace with actual SDK call to set power if available.
            // mUhfrManager.setPower(power);
            promise.resolve(null);
        } catch (Exception e) {
            promise.reject("POWER_ERROR", e);
        }
    }

    @ReactMethod
    public void close(Promise promise) {
        try {
            if (mUhfrManager != null) {
                try {
                    mUhfrManager.close();
                } catch (Exception ignored) {}
                mUhfrManager = null;
            }
            promise.resolve(null);
        } catch (Exception e) {
            promise.reject("CLOSE_ERROR", e);
        }
    }

    @ReactMethod
    public void addListener(String eventName) {
        // Required for RN event emitter, no-op
    }

    @ReactMethod
    public void removeListeners(Integer count) {
        // Required for RN event emitter, no-op
    }

    private void sendEvent(String eventName, WritableMap params) {
        try {
            if (reactContext != null && reactContext.hasActiveCatalystInstance()) {
                reactContext
                    .getJSModule(DeviceEventManagerModule.RCTDeviceEventEmitter.class)
                    .emit(eventName, params);
            }
        } catch (Exception e) {
            // Log or handle error
        }
    }

    private final BroadcastReceiver keyReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            int keyCode = intent.getIntExtra("keyCode", 0);
            boolean keyDown = intent.getBooleanExtra("keydown", false);
            if (keyDown && keyUpFlag) {
                keyUpFlag = false;
                // Trigger scan here (same as your getTagOnce logic)
                new Thread(() -> {
                    try {
                        byte[] readBytes = new byte[12];
                        byte[] accessBytes = Tools.HexString2Bytes("00000000");
                        Reader.READER_ERR er = mUhfrManager.getTagData(1,2,6,readBytes,accessBytes,(short)1000);
                        mainHandler.post(() -> {
                            WritableMap mapForEvent = Arguments.createMap();
                            if (er == Reader.READER_ERR.MT_OK_ERR) {
                                String hexValue = Tools.Bytes2HexString(readBytes, readBytes.length);
                                mapForEvent.putString("rawHex", hexValue);
                            } else {
                                mapForEvent.putString("rawHex", "-1");
                            }
                            sendEvent("KeyScan", mapForEvent);
                            try {
                                SoundPoolMgr.getInstance(reactContext).play(2);
                            } catch (Exception ignored) {}
                        });
                    } catch (Exception e) {
                        mainHandler.post(() -> {
                            WritableMap errorMap = Arguments.createMap();
                            errorMap.putString("rawHex", "-1");
                            sendEvent("KeyScan", errorMap);
                        });
                    }
                }).start();
            } else if (!keyDown) {
                keyUpFlag = true;
            }
        }
    };
}
