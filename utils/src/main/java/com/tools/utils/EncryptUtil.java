package com.tools.utils;

import android.util.Base64;
import android.util.Log;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.spec.SecretKeySpec;

public class EncryptUtil {
	private static final String KEY = "h0xu8j96qxt2r0tu";
	public EncryptUtil() {
	}

	public static String md5(String string) {
		byte[] hash;
		try {
			hash = MessageDigest.getInstance("MD5").digest(string.getBytes("UTF-8"));
		} catch (NoSuchAlgorithmException var7) {
			throw new RuntimeException("Huh, MD5 should be supported?", var7);
		} catch (UnsupportedEncodingException var8) {
			throw new RuntimeException("Huh, UTF-8 should be supported?", var8);
		}

		StringBuilder hex = new StringBuilder(hash.length * 2);
		byte[] var6 = hash;
		int var5 = hash.length;

		for (int var4 = 0; var4 < var5; ++var4) {
			byte b = var6[var4];
			if ((b & 255) < 16) {
				hex.append("0");
			}

			hex.append(Integer.toHexString(b & 255));
		}

		return hex.toString();
	}

	public static String getBase64(String str) {
		return new String(Base64.encode(str.getBytes(), Base64.DEFAULT));
	}

	public static String getBase64(byte[] bytes) {
		return new String(Base64.encode(bytes, Base64.DEFAULT));
	}

	public static String decodeBase64(String str) {
		return new String(Base64.decode(str.getBytes(), Base64.DEFAULT));
	}

	/**
	 * AES加密
	 * @param content 待加密的内容
	 * @param encryptKey 加密密钥
	 * @return 加密后的byte[]
	 * @throws Exception
	 */
	public static byte[] aesEncryptToBytes(String content, String encryptKey) throws Exception {
		KeyGenerator kgen = KeyGenerator.getInstance("AES");
		kgen.init(128, new SecureRandom(encryptKey.getBytes()));

		Cipher cipher = Cipher.getInstance("AES");
		cipher.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(kgen.generateKey().getEncoded(), "AES"));

		return cipher.doFinal(content.getBytes("utf-8"));
	}

	/**
	 * AES加密为base 64 code
	 * @param content 待加密的内容
	 * @param encryptKey 加密密钥
	 * @return 加密后的base 64 code
	 * @throws Exception
	 */
	public static String aesEncrypt(String content, String encryptKey) throws Exception {
		return getBase64(aesEncryptToBytes(content, encryptKey));
	}

	public static String vcodeEncrypt(String string){
		byte[] hash;
		try {
			MessageDigest md = MessageDigest.getInstance("MD5");
			md.update(string.getBytes());
			hash = md.digest();
			return getBase64(hash).trim();
		} catch (NoSuchAlgorithmException e) {
			e.printStackTrace();
		}
		return null;
	}

//	public static String passwordEncrypt(String string){
//		byte[] hash;
//		try {
//			MessageDigest md = MessageDigest.getInstance("MD5");
//			md.update(string.getBytes());
//			hash = md.digest();
//			return URLEncoder.encode(getBase64(hash).trim(), "utf-8");
//		} catch (NoSuchAlgorithmException e) {
//			e.printStackTrace();
//		}catch (UnsupportedEncodingException e) {
//			e.printStackTrace();
//		}
//		return null;
//	}
}
