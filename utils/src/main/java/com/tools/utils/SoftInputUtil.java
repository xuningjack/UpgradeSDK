package com.tools.utils;

import android.content.Context;
import android.view.View;
import android.view.inputmethod.InputMethodManager;

/**
 * Created by Administrator on 2016/5/9.
 */
public class SoftInputUtil {

    //显示键盘
    public static void showSoftInput(Context context, View anchorView){
        InputMethodManager imm = (InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
        imm.showSoftInput(anchorView,0);
    }

    //隐藏键盘
    public static void  hideSoftInput(Context context, View anchorView){
        InputMethodManager imm = (InputMethodManager) context.getSystemService(Context.INPUT_METHOD_SERVICE);
        imm.hideSoftInputFromWindow(anchorView.getWindowToken(), 0); //强制隐藏键盘
    }
}
