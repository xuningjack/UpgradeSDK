package com.upgrade.log;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.PackageManager.NameNotFoundException;
import android.os.Build;
import android.os.Environment;
import android.os.Looper;
import android.widget.Toast;
import com.tools.utils.LogUtils;
import com.upgrade.Constants;

import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.lang.Thread.UncaughtExceptionHandler;
import java.lang.reflect.Field;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Iterator;
import java.util.Map;
import java.util.Properties;

/**
 * UncaughtException处理类,当程序发生Uncaught异常的时候,有该类 来接管程序,并记录 发送错误报告.
 */
public class CrashHandler implements UncaughtExceptionHandler {
    public static final String TAG = "CrashHandler";
    private static final CrashHandler INSTANCE = new CrashHandler();
    private Context mContext;
    /**
     * 系统默认的UncaughtException处理类
     */
    private UncaughtExceptionHandler mDefaultHandler;
    /**
     * 使用Properties来保存设备的信息和错误堆栈信息
     */
    private Properties mDeviceCrashInfo = new Properties();
    private static final String VERSION_NAME = "versionName";
    private static final String VERSION_CODE = "versionCode";
    private static final String STACK_TRACE = "STACK_TRACE";
    private static final String CURRENT_TIME = "CURRENT_TIME";
    /**
     * 错误报告文件的扩展名
     */
    private static final String CRASH_REPORTER_EXTENSION = ".txt";

    private CrashHandler() {
    }

    public static CrashHandler getInstance() {
        return INSTANCE;
    }

    /**
     * 初始化,注册Context对象, 获取系统默认的UncaughtException处理器, 设置该CrashHandler为程序的默认处理器
     *
     * @param context
     */
    public void init(Context context) {
        mContext = context;
        mDefaultHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler(this);
    }

    @Override
    public void uncaughtException(Thread thread, Throwable throwable) {
        if (!handleException(throwable) && mDefaultHandler != null) {
            mDefaultHandler.uncaughtException(thread, throwable);
        } else {
            try {
                Thread.sleep(3000);
            } catch (InterruptedException e) {
                LogUtils.e(Constants.LOG_TAG + TAG, e);
            }
            android.os.Process.killProcess(android.os.Process.myPid());
            System.exit(10);
        }
    }

    /**
     * 自定义错误处理,收集错误信息 发送错误报告等操作均在此完成. 开发者可以根据自己的情况来自定义异常处理逻辑
     *
     * @param throwable
     * @return true:如果处理了该异常信息;否则返回false
     */
    private boolean handleException(Throwable throwable) {
        if (throwable == null) {
            return true;
        }
        LogUtils.e(Constants.LOG_TAG + TAG, getExceptionTrace(throwable));
        // 使用Toast来显示异常信息
        new Thread() {
            @Override
            public void run() {
                Looper.prepare();
                Toast.makeText(mContext, "对不起，程序出错了，请重试。", Toast.LENGTH_SHORT).show();
                Looper.loop();
            }
        }.start();
        LogUtils.e(Constants.LOG_TAG + TAG, getExceptionTrace(throwable));
        // 收集设备信息
        collectCrashDeviceInfo(mContext);
        // 保存错误报告文件
        String crashFileName = saveCrashInfoToFile(throwable);
        LogUtils.d(Constants.LOG_TAG + TAG, "lib project crashed, message saved to:" + crashFileName);
        return true;
    }

    private String getExceptionTrace(Throwable throwable) {
        if (throwable != null) {
            StringWriter stringWriter = new StringWriter();
            PrintWriter printWriter = new PrintWriter(stringWriter);
            throwable.printStackTrace(printWriter);
            return stringWriter.toString();
        }
        return "No Exception";
    }

    /**
     * 收集程序崩溃的设备信息
     *
     * @param context
     */
    public void collectCrashDeviceInfo(Context context) {
        try {
            PackageManager packageManager = context.getPackageManager();
            PackageInfo packageInfo = packageManager.getPackageInfo(context.getPackageName(),
                    PackageManager.GET_ACTIVITIES);
            if (packageInfo != null) {
                mDeviceCrashInfo.put(VERSION_NAME, packageInfo.versionName == null ? "not set"
                        : packageInfo.versionName);
                mDeviceCrashInfo.put(VERSION_CODE, packageInfo.versionCode);
            }
        } catch (NameNotFoundException e) {
            LogUtils.e(Constants.LOG_TAG + TAG, "Error while collect package info", e);
        }

        Field[] fields = Build.class.getDeclaredFields();
        for (Field field : fields) {
            try {
                field.setAccessible(true);
                mDeviceCrashInfo.put(field.getName(), field.get(null));
                LogUtils.d(Constants.LOG_TAG + TAG, field.getName() + " : " + field.get(null));

            } catch (Exception e) {
                LogUtils.e(Constants.LOG_TAG + TAG, "Error while collect crash info", e);
            }
        }
        mDeviceCrashInfo.put("VERSION_CODES.BASE", Build.VERSION_CODES.BASE);
        mDeviceCrashInfo.put("SDK", Build.VERSION.SDK);
        mDeviceCrashInfo.put("VERSION.RELEASE", Build.VERSION.RELEASE);
    }

    /**
     * 保存错误信息到文件中
     *
     * @param throwable
     * @return
     */
    private String saveCrashInfoToFile(Throwable throwable) {
        StringWriter stringWriter = new StringWriter();
        PrintWriter printWriter = new PrintWriter(stringWriter);
        throwable.printStackTrace(printWriter);
        Throwable throwableCause = throwable.getCause();
        while (throwableCause != null) {
            throwableCause.printStackTrace(printWriter);
            throwableCause = throwableCause.getCause();
        }
        String result = stringWriter.toString();
        printWriter.close();
        String date = new SimpleDateFormat("yyyy-MM-dd HH-mm-ss").format(new Date());
        mDeviceCrashInfo.put(CURRENT_TIME, date);
        mDeviceCrashInfo.put(STACK_TRACE, result);
        StringBuilder stringBuilder = new StringBuilder();
        Iterator iterator = mDeviceCrashInfo.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry entry = (Map.Entry) iterator.next();
            stringBuilder.append(entry.getKey()).append("=").append(entry.getValue()).append("\n");
        }
        try {
            // 获取SDCard目录,2.2的时候为:/mnt/sdcart
            // 2.1的时候为：/sdcard，所以使用静态方法得到路径会好一点。
            File sdCardDir = Environment.getExternalStorageDirectory();
            StringBuilder filePath = new StringBuilder();
            filePath.append(sdCardDir).append("/").append(mContext.getPackageName()).append("/").append(date)
                    .append(CRASH_REPORTER_EXTENSION);
            File file = new File(filePath.toString());
            if (!file.getParentFile().exists()) {
                file.getParentFile().mkdirs();
            }
            FileOutputStream outStream = new FileOutputStream(file);
            outStream.write(stringBuilder.toString().getBytes());
            outStream.close();
            return file.getPath();
        } catch (Exception e) {
            LogUtils.e(Constants.LOG_TAG + TAG, "an error occured while writing report file...", e);
        }
        return null;
    }
}