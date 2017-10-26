package com.upgrade.net;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import org.json.JSONException;

public class JsonHelper {
	public static <T> T getResultBean(String s, TypeToken<T> type) throws JSONException {
		Gson gson = new GsonBuilder().excludeFieldsWithoutExposeAnnotation().create();
		return (T) gson.fromJson(s, type.getType());
	}

}
