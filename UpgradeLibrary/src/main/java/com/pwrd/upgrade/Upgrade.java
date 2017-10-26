package com.pwrd.upgrade;

import com.google.gson.annotations.Expose;
import com.google.gson.annotations.SerializedName;

import java.io.Serializable;

public class Upgrade implements Serializable {
	@Expose
	@SerializedName("minCode")
	private int minCode;
	@Expose
	@SerializedName("badCode")
	private String badCode;

	public int getMinCode() {
		return minCode;
	}

	public void setMinCode(int minCode) {
		this.minCode = minCode;
	}

	public String getBadCode() {
		return badCode;
	}

	public void setBadCode(String badCode) {
		this.badCode = badCode;
	}
}
