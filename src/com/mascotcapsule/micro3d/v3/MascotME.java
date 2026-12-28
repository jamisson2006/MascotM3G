/*
 * MIT License
 * Copyright (c) 2026 Roman Lahin
 */

package com.mascotcapsule.micro3d.v3;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;

public class MascotME {
	static String version = "MascotM3G 0.1 (MascotME 1.1.1)";
	
	// Debug options:
	
	// FPS counter.
	static boolean showFPS = false;
	
	// Detailed frametime metrics.
	// Includes Graphic3D.bind, .flush, .release calls, and figure, primitives, command lists submitting.
	static boolean showTimeMetrics = false;
	
	// Heap memory usage. Warning, can reduce performance.
	static boolean showHeapUsage = false;
	
	// Enhancements:
	
	// Mirrors every drawn figure as M3G scene nodes. Uses extra memory.
	static boolean m3gModels = false;
	
	// Converts horizonal fov to vertical in order to fix narrow camera when portrait mode games are launched in landscape mode.
	static boolean horizontalFovFix;
	
	// Frame buffer related hacks:
	
	// Compatibility hack, does not affect performance.
	// Color used to clear framebuffer when Graphics3D is bind.
	// Can be used to reduce graphical artifacts in games that draw semitransparent geometry over 2D graphics.
	
	
	// Compatibility hack, does not affect performance.
	// Uses dummy Canvas object to detect framebuffer size.
	// Can reduce graphical artifacts in games that use viewport clipping.
	static boolean fbSizeWorkaround = false;
	
	
	
	// Clipping related hacks:
	
	// Performance hack, medium performance impact.
	// Disables clipping of polygons intersecting camera's near plane.
	// Can lead to high polygon warping near camera.
	static boolean noNearClipping = false;
	// Performance hack, medium performance impact.
	// Disables far plane polygon clipping.
	// Can lead to polygons abruptly disappearing beyound maximum view distance.
	static boolean noFarClipping = false;
	// Performance hack, medium performance impact.
	// Disables toon shading polygon splitting.
	// Can lead to reduced toon shading quality.
	static boolean noToonSplitting = false;
	
	// Performance hacks related to various rasterization features:
	
	// Performance hacks, high performance impact
	// noLighting disables vertex lighting. Also disables environment mapping due to technical reasons.
	// noEnvMapping disables environment mapping.
	// noBlending hides polygons and sprites with blending enabled.
	static boolean noLighting = false, noEnvMapping = false, noBlending = false;
	
	static {
		loadSettings();
	}
	
	private static final void parseKey(String key, String value) {
		try {
			if (key.equals("m3gModels")) {
				m3gModels = Integer.parseInt(value) == 1;
			} else if (key.equals("showFPS")) {
				showFPS = Integer.parseInt(value) == 1;
			} else if (key.equals("showTimeMetrics")) {
				showTimeMetrics = Integer.parseInt(value) == 1;
			} else if (key.equals("showHeapUsage")) {
				showHeapUsage = Integer.parseInt(value) == 1;
			} else if (key.equals("horizontalFovFix")) {
				horizontalFovFix = Integer.parseInt(value) == 1;
			} else if (key.equals("fbSizeWorkaround")) {
				fbSizeWorkaround = Integer.parseInt(value) == 1;
			} else if (key.equals("noNearClipping")) {
				noNearClipping = Integer.parseInt(value) == 1;
			} else if (key.equals("noFarClipping")) {
				noFarClipping = Integer.parseInt(value) == 1;
			} else if (key.equals("noToonSplitting")) {
				noToonSplitting = Integer.parseInt(value) == 1;
			} else if (key.equals("noLighting")) {
				noLighting = Integer.parseInt(value) == 1;
			} else if (key.equals("noEnvMapping")) {
				noEnvMapping = Integer.parseInt(value) == 1;
			} else if (key.equals("noBlending")) {
				noBlending = Integer.parseInt(value) == 1;
			} else {
				throw new IllegalArgumentException(key);
			}
		} catch (NumberFormatException e) {
			throw new NumberFormatException(key + " = " + value);
		}
	}
	
	private static final void loadSettings() {
		InputStream is = null;
		
		try {
			is = (new Object()).getClass().getResourceAsStream("/mascotme.ini");
			if (is == null) return;
			
			ByteArrayOutputStream baos = new ByteArrayOutputStream();
			byte[] buffer = new byte[Math.max(1024, is.available())];

			int len;
			while ((len = is.read(buffer)) != -1) {
				baos.write(buffer, 0, len);
			}
			
			String iniText = new String(baos.toByteArray());
			
			for (int start = 0; start < iniText.length(); ) {
				int lineEnd = iniText.indexOf('\n', start);
				if (lineEnd == -1) lineEnd = iniText.length();
				
				int tmp = start;
				start = lineEnd + 1;
				try {
					String line = iniText.substring(tmp, lineEnd);

					line = line.trim();
					if (line.length() == 0) continue;
					if (line.charAt(0) == '#') continue;
					if (line.charAt(0) == ';') continue;

					int equalsIdx = line.indexOf('=');
					if (equalsIdx == -1) throw new IllegalArgumentException(line);

					String key = line.substring(0, equalsIdx).trim();
					String value = line.substring(equalsIdx + 1).trim();
					
					parseKey(key, value);
				} catch (Exception e) {
					e.printStackTrace();
				}
			}

		} catch (Exception e) {
			e.printStackTrace();
		} finally {
			try {
				if (is != null) is.close();
			} catch (IOException e) {}
		}
	}
}
