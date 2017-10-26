package com.upgrade.bean;

import com.google.gson.annotations.Expose;
import com.google.gson.annotations.SerializedName;

public class StandardBaseResult<T> {

	public static final int DEFAULT_CODE = -1;
	public static final int NETWORK_UNAVAILABLE_CODE = -2;

	@Expose
	@SerializedName("code")
	protected int code = DEFAULT_CODE;//默认失败
	@Expose
	@SerializedName("msg")
	protected String message;
	@Expose
	@SerializedName("result")
	protected T result;

	public int getCode() {
		return code;
	}

	public void setCode(int code) {
		this.code = code;
	}

	public String getMessage() {
		return message;
	}

	public void setMessage(String message) {
		this.message = message;
	}

	public T getResult() {
		return result;
	}

	public void setResult(T result) {
		this.result = result;
	}

	@Override
	public String toString() {
		return "StandardBaseResult{" +
		  "code=" + code +
		  ", message='" + message + '\'' +
		  ", result=" + result +
		  '}';
	}
}
