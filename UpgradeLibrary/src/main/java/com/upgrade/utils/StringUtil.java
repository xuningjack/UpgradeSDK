package com.upgrade.utils;

import android.net.Uri;
import android.text.Html;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Random;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class StringUtil {
	private static final ConcurrentHashMap<String, Pattern> PATTERNS = new ConcurrentHashMap<String, Pattern>();

	/**
	 * Returns the contents of inputStream as a string converted according to
	 * the encoding declared in encoding.
	 *
	 * @param inputStream
	 * @param encoding
	 * @return Contents of inputStream
	 */
	public static String readFromStream(InputStream inputStream, String encoding) {
		if (inputStream == null)
			return "";

		int i = -1;
		ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
		try {
			while ((i = inputStream.read()) != -1) {
				byteArrayOutputStream.write(i);
			}

			return encoding == null ? byteArrayOutputStream.toString() : byteArrayOutputStream.toString(encoding);
		} catch (IOException e) {
			return "";
		}
	}

	public static String readFromStream(InputStream inputStream) {
		return readFromStream(inputStream, null);
	}

	public static boolean isNullOrEmpty(String text) {
		return text == null || text.length() == 0 || text.equals("null");
	}

	public static String validate(String input) {
		return input == null ? "" : input;
	}

	/**
	 * Finds the first string by giving regex pattern, if pattern contains
	 * mutilple group, returns the first. pattern will be cached
	 *
	 * @param pattern    if empty then return original text
	 * @param text
	 * @param ignoreCase
	 * @return
	 */
	public static String findString(String pattern, String text, boolean ignoreCase) {
		if (isNullOrEmpty(text))
			return "";

		Pattern regexPattern;

		if (PATTERNS.containsKey(pattern)) {
			regexPattern = PATTERNS.get(pattern);
		} else if (ignoreCase) {
			regexPattern = Pattern.compile(pattern, Pattern.CASE_INSENSITIVE);
			PATTERNS.put(pattern + true, regexPattern);
		} else {
			regexPattern = Pattern.compile(pattern);
			PATTERNS.put(pattern, regexPattern);
		}

		final Matcher matcher = regexPattern.matcher(text);
		if (matcher.find())
			if (matcher.groupCount() > 0)
				return matcher.group(1);
			else
				return matcher.group();

		return "";
	}

	/**
	 * Finds the first string by giving regex pattern, if pattern contains
	 * mutilple group, returns the first. pattern will be cached
	 *
	 * @param pattern
	 * @param text
	 * @return
	 */
	public static String findString(String pattern, String text) {
		return findString(pattern, text, false);
	}

	/**
	 * Finds the first string by giving regex pattern, if pattern contains
	 * mutilple group, returns the first. pattern will be cached
	 *
	 * @param pattern if empty then return original text
	 * @param text
	 * @return empty string or string found
	 */
	public static ArrayList<String> findStrings(String pattern, String text, boolean ignoreCase) {
		final ArrayList<String> result = new ArrayList<String>();

		if (isNullOrEmpty(text))
			return result;

		Pattern regexPattern;

		if (PATTERNS.containsKey(pattern + ignoreCase)) {
			regexPattern = PATTERNS.get(pattern + ignoreCase);
		} else if (ignoreCase) {
			regexPattern = Pattern.compile(pattern, Pattern.CASE_INSENSITIVE);
			PATTERNS.put(pattern + ignoreCase, regexPattern);
		} else {
			regexPattern = Pattern.compile(pattern);
			PATTERNS.put(pattern + ignoreCase, regexPattern);
		}

		final Matcher matcher = regexPattern.matcher(text);
		// if pattern contains group, return the first
		while (matcher.find()) {
			if (matcher.groupCount() > 0)
				result.add(matcher.group(1));
			else
				result.add(matcher.group());
		}

		return result;
	}

	/**
	 * Finds the first string by giving regex pattern, if pattern contains
	 * mutilple group, returns the first. pattern will be cached
	 *
	 * @param pattern
	 * @param text
	 * @return
	 */
	public static ArrayList<String> findStrings(String pattern, String text) {
		return findStrings(pattern, text, false);
	}

	/**
	 * Replaces each substring of this string that matches the given regex
	 * pattern pattern will be cached
	 *
	 * @param text        text to be searched
	 * @param pattern
	 * @param replacement
	 * @return
	 */
	public static String replaceAll(String text, String pattern, String replacement) {
		Pattern regexPattern;

		if (PATTERNS.containsKey(pattern)) {
			regexPattern = PATTERNS.get(pattern);
		} else {
			regexPattern = Pattern.compile(pattern);
			PATTERNS.put(pattern, regexPattern);
		}

		return regexPattern.matcher(text).replaceAll(replacement);
	}

	/**
	 * Replaces each substring of this string that matches the given
	 * charSequence pattern will be cached
	 *
	 * @param text        text to be searched
	 * @param target
	 * @param replacement
	 * @return
	 */
	public static String replace(String text, CharSequence target, CharSequence replacement) {
		Pattern regexPattern;
		final String pattern = target.toString();
		if (PATTERNS.containsKey(pattern)) {
			regexPattern = PATTERNS.get(pattern);
		} else {
			regexPattern = Pattern.compile(pattern, Pattern.LITERAL);
			PATTERNS.put(pattern, regexPattern);
		}

		return regexPattern.matcher(text).replaceAll(Matcher.quoteReplacement(replacement.toString()));
	}

	/**
	 * Concats an array with specified String
	 *
	 * @param str     String to concat an array
	 * @param objects array elements
	 * @param <T>     element type
	 * @return string
	 */
	public static <T> String concat(String str, T[] objects) {
		final StringBuilder builder = new StringBuilder();

		for (T object : objects) {
			builder.append(object);
			builder.append(str);
		}

		return builder.length() > 1 ? builder.substring(0, builder.length() - 1) : "";
	}

	/**
	 * return the MD5 value of a String.
	 *
	 * @param str original String
	 * @return MD5
	 */
	public static String MD5(String str) {
		if (StringUtil.isNullOrEmpty(str))
			return "";
		try {
			MessageDigest md5 = MessageDigest.getInstance("MD5");
			char[] charArray = str.toCharArray();
			byte[] byteArray = new byte[charArray.length];
			for (int i = 0; i < charArray.length; i++) {
				byteArray[i] = (byte) charArray[i];
			}
			byte[] md5Bytes = md5.digest(byteArray);

			StringBuilder hexValue = new StringBuilder();
			for (byte md5Byte : md5Bytes) {
				int val = ((int) md5Byte) & 0xff;
				if (val < 16) {
					hexValue.append("0");
				}
				hexValue.append(Integer.toHexString(val));
			}
			return hexValue.toString();
		} catch (NoSuchAlgorithmException e) {
			e.printStackTrace();
		}
		return "";
	}

	/**
	 * Remove all space characters including the full-width space characters
	 * from the beginning and the end.
	 *
	 * @param str original String
	 * @return trimmed string
	 */
	public static String trim(String str) {
		int i = str.length();
		int j = 0;
		char[] arrayOfChar = str.toCharArray();
		while ((j < i) && (arrayOfChar[j] <= ' ') || arrayOfChar[j] == '　')
			++j;
		while ((j < i) && (arrayOfChar[(i - 1)] <= ' ' || arrayOfChar[(i - 1)] == '　'))
			--i;
		return (((j > 0) || (i < str.length())) ? str.substring(j, i) : str);
	}

	public static boolean isEmail(String content) {
		// String check =
		// "^([a-zA-Z0-9_\\-\\.]+)@((\\[[0-9]{1,3}\\.[0-9]{1,3}\\.[0-9]{1,3}\\.)|(([a-zA-Z0-9\\-]+\\.)+))([a-zA-Z]{2,4}|[0-9]{1,3})(\\]?)$";
		String check = "^[0-9a-zA-Z._]+@(([0-9a-zA-Z]+)[.])+[a-z]{2,4}$";// "^([a-z0-9A-Z]+[-_|\\.]?)+[a-z0-9A-Z]@([a-z0-9A-Z]+(-[a-z0-9A-Z]+)?\\.)+[a-zA-Z]{2,}$";
		Pattern regex = Pattern.compile(check);
		Matcher matcher = regex.matcher(content);
		return matcher.matches();
	}

	public static boolean isPhone(String content) {
		// String check =
		// "((^(13|15|18)[0-9]{9}$)|(^0[1,2]{1}\\d{1}-?\\d{8}$)|(^0[3-9] {1}\\d{2}-?\\d{7,8}$)|(^0[1,2]{1}\\d{1}-?\\d{8}-(\\d{1,4})$)|(^0[3-9]{1}\\d{2}-? \\d{7,8}-(\\d{1,4})$))";
		String check = "^010\\d{8}$";// "^((13[0-9])|(14[0-9])|(15[^4,\\D])|(17[0-9])|(18[0-9]))\\d{8}$";
		Pattern regex = Pattern.compile(check);
		Matcher matcher = regex.matcher(content);
		return matcher.matches();
	}

	// Stirng中间部分显示红色字体(TextView需调用tv.setMovementMethod(LinkMovementMethod.getInstance());)
	public static CharSequence redString(String preContent, String redContent, String lastContent) {

		StringBuffer sb = new StringBuffer();
		sb.append(preContent).append("<font size=5 color=#ff0000>").append(redContent).append("</font>")
		  .append(lastContent);

		return Html.fromHtml(sb.toString());
	}

	public static String uriToFilePath(Uri fileUri) {
		if (fileUri == null)
			return null;
		else {
			return fileUri.toString().replaceAll("file://", "");
		}
	}

	public static String generateRandomString(int length) {
		String str = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
		StringBuffer buffer = new StringBuffer();
		Random random = new Random();
		for (int i = 0; i < length; i++) {
			int position = random.nextInt(str.length());
			buffer.append(str.charAt(position));
		}
		return buffer.toString();
	}

/*	*//**
	 * 判定输入汉字
	 *
	 * @param c
	 * @return
	 *//*
	public static boolean isChinese(char c) {
		Character.UnicodeBlock ub = Character.UnicodeBlock.of(c);
		if (ub == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS
		  || ub == Character.UnicodeBlock.CJK_COMPATIBILITY_IDEOGRAPHS
		  || ub == Character.UnicodeBlock.CJK_UNIFIED_IDEOGRAPHS_EXTENSION_A
		  || ub == Character.UnicodeBlock.GENERAL_PUNCTUATION
		  || ub == Character.UnicodeBlock.CJK_SYMBOLS_AND_PUNCTUATION
		  || ub == Character.UnicodeBlock.HALFWIDTH_AND_FULLWIDTH_FORMS) {
			return true;
		}
		return false;
	}

	*//**
	 * 检测String是否全是中文
	 *
	 * @param name
	 * @return
	 *//*
	public static boolean checkNameChinese(String name) {
		boolean res = true;
		char[] cTemp = name.toCharArray();
		for (int i = 0; i < name.length(); i++) {
			if (!isChinese(cTemp[i])) {
				res = false;
				break;
			}
		}
		return res;
	}*/

	/**
	 * 检测String是否为身份证号码
	 *//*
	public static boolean isIDNumber(String idNumber) {
		Pattern idNumPattern = Pattern.compile("^[1-9]\\d{5}[1-9]\\d{3}((0\\d)|(1[0-2]))(([0|1|2]\\d)|3[0-1])\\d{3}([0-9]|X)$");
		Matcher idNumMatcher = idNumPattern.matcher(idNumber);
		if (idNumMatcher.matches()) {
			return true;
		} else {
			return false;
		}
	}*/
}
