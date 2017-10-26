package com.tools.utils;

import android.content.Context;
import android.widget.Toast;

public class ToastUtils {

	private static ToastUtils INSTANCE;
	private Context mContext;
    private Toast mSingleToast = null;
    
	private ToastUtils(Context context) {
        mContext = context.getApplicationContext();
    }

    public synchronized static ToastUtils getInstance(Context context) {
        if (INSTANCE == null)
            INSTANCE = new ToastUtils(context);
        return INSTANCE;
    }
    
    public void showToast(int textId){
    	showToast(mContext.getString(textId), Toast.LENGTH_SHORT);
    }
    
    public void showToast(CharSequence text){
    	showToast(text, Toast.LENGTH_SHORT);
    }
    
    public void showToast(int textId, int duration){
    	showToast(mContext.getString(textId), duration);
    }
    
    public void showToast(CharSequence text, int duration){
        if(null == mContext) return;

    	if(null == mSingleToast){
    		mSingleToast = Toast.makeText(mContext, text, duration);
    	}else{
//    		mSingleToast.cancel();
    		mSingleToast.setText(text);
        	mSingleToast.setDuration(duration);
    	}
    	mSingleToast.show();
    }

    public void cancelToast(){
        if (mSingleToast != null){
            mSingleToast.cancel();
        }
    }

}
