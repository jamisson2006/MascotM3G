/*
 * MIT License
 * Copyright (c) 2026 Jamisson Tavares
 * M3G (JSR-184) backend for MascotME.
 */
package com.mascotcapsule.micro3d.v3;

import java.util.Hashtable;
import javax.microedition.lcdui.Graphics;
import javax.microedition.m3g.*;

/**
 * Receives screen-space triangles in painter's order and draws them with M3G
 * immediate mode. Consecutive triangles with the same state share one draw call.
 * javax.microedition.m3g.Graphics3D is fully qualified: this package has its own Graphics3D.
 */
final class M3GRenderer {
	private static final int MAX_TRIS = 85;
	private static final int MAX_VERTS = MAX_TRIS * 3;

	//Blend modes, same numbering as the original rasterizer
	static final int BLEND_NONE = 0, BLEND_HALF = 1, BLEND_ADD = 2, BLEND_SUB = 3;

	private final short[] pos = new short[MAX_VERTS * 3];
	private final short[] uv = new short[MAX_VERTS * 2];
	private final short[] envUv = new short[MAX_VERTS * 2];
	private final byte[] col = new byte[MAX_VERTS * 4];

	private final VertexArray posArr = new VertexArray(MAX_VERTS, 3, 2);
	private final VertexArray uvArr = new VertexArray(MAX_VERTS, 2, 2);
	private final VertexArray envUvArr = new VertexArray(MAX_VERTS, 2, 2);
	private final VertexArray colArr = new VertexArray(MAX_VERTS, 4, 1);

	private final VertexBuffer vertices = new VertexBuffer();
	private final TriangleStripArray[] indices = new TriangleStripArray[MAX_TRIS + 1];
	private final Appearance appearance = new Appearance();
	private final CompositingMode compositing = new CompositingMode();
	private final Camera camera = new Camera();
	private final Transform projection = new Transform();
	private final Transform identity = new Transform();
	private final float[] matrix = new float[16];
	private final boolean multiTexture;

	private javax.microedition.m3g.Graphics3D g3d;
	private Graphics target;
	private int prevTx, prevTy, prevClipX, prevClipY, prevClipW, prevClipH;

	//State of the pending batch
	private int count;
	private Texture tex, env;
	private boolean keyed;
	private int blend;

	M3GRenderer() {
		PolygonMode polygonMode = new PolygonMode();
		polygonMode.setCulling(PolygonMode.CULL_NONE); //Culling is done by the front end
		polygonMode.setPerspectiveCorrectionEnable(false); //MCv3 is affine
		appearance.setPolygonMode(polygonMode);

		//MCv3 has no depth buffer, visibility comes from polygon sorting
		compositing.setDepthTestEnable(false);
		compositing.setDepthWriteEnable(false);
		appearance.setCompositingMode(compositing);

		vertices.setColors(colArr);

		Hashtable properties = javax.microedition.m3g.Graphics3D.getProperties();
		Object units = properties.get("numTextureUnits");
		multiTexture = units instanceof Integer && ((Integer) units).intValue() >= 2;
	}

	void begin(Graphics graphics, int clipX, int clipY, int clipW, int clipH) {
		prevTx = graphics.getTranslateX();
		prevTy = graphics.getTranslateY();
		prevClipX = graphics.getClipX();
		prevClipY = graphics.getClipY();
		prevClipW = graphics.getClipWidth();
		prevClipH = graphics.getClipHeight();
		graphics.translate(-prevTx, -prevTy);
		graphics.setClip(clipX, clipY, clipW, clipH);
		target = graphics;

		g3d = javax.microedition.m3g.Graphics3D.getInstance();
		//No depth buffer and no clear: existing 2D content stays on screen
		g3d.bindTarget(graphics, false, 0);
		g3d.setViewport(clipX, clipY, clipW, clipH);

		//Map screen pixels to normalized device coordinates
		for (int i = 0; i < 16; i++) matrix[i] = 0;
		matrix[0] = 2f / clipW;
		matrix[3] = -1f - 2f * clipX / clipW;
		matrix[5] = -2f / clipH;
		matrix[7] = 1f + 2f * clipY / clipH;
		matrix[10] = 1f;
		matrix[15] = 1f;
		projection.set(matrix);
		camera.setGeneric(projection);
		g3d.setCamera(camera, null);
	}

	void end() {
		try {
			draw();
		} finally {
			g3d.releaseTarget();
			target.setClip(prevClipX, prevClipY, prevClipW, prevClipH);
			target.translate(prevTx, prevTy);
			target = null;
			tex = env = null;
			count = 0;
		}
	}

	/** Must be called before the three vertex() calls of every triangle. */
	void triangle(Texture newTex, boolean newKeyed, Texture newEnv, int newBlend) {
		if (count == MAX_VERTS || newTex != tex || newKeyed != keyed || newEnv != env || newBlend != blend) {
			draw();
			tex = newTex;
			keyed = newKeyed;
			env = newEnv;
			blend = newBlend;
		} else if (env != null && !multiTexture) {
			draw(); //Two passes per triangle, to keep painter's order
		}
	}

	/**
	 * @param u texel coordinate with 4 fractional bits
	 * @param eu environment map texel coordinate with 4 fractional bits
	 */
	void vertex(int x, int y, int rgb, int u, int v, int eu, int ev) {
		int i = count++;
		pos[i * 3] = (short) x;
		pos[i * 3 + 1] = (short) y;
		col[i * 4] = (byte) (rgb >> 16);
		col[i * 4 + 1] = (byte) (rgb >> 8);
		col[i * 4 + 2] = (byte) rgb;
		col[i * 4 + 3] = (byte) (blend == BLEND_HALF ? 128 : 255);
		uv[i * 2] = (short) u;
		uv[i * 2 + 1] = (short) v;
		envUv[i * 2] = (short) eu;
		envUv[i * 2 + 1] = (short) ev;
	}

	private void draw() {
		if (count == 0) return;
		int tris = count / 3;
		if (indices[tris] == null) {
			int[] lengths = new int[tris];
			for (int i = 0; i < tris; i++) lengths[i] = 3;
			indices[tris] = new TriangleStripArray(0, lengths);
		}

		posArr.set(0, count, pos);
		colArr.set(0, count, col);
		vertices.setPositions(posArr, 1f, null);

		if (tex != null) {
			uvArr.set(0, count, uv);
			vertices.setTexCoords(0, uvArr, 1f / (16 << tex.widthBit), null);
			//UVs use one scale for both axes, so V is rescaled by a texture transform
			Texture2D t = texture2D(tex, keyed, blend == BLEND_SUB);
			t.setScale(1f, (float) tex.paddedWidth / tex.paddedHeight, 1f);
			appearance.setTexture(0, t);
		} else {
			vertices.setTexCoords(0, null, 1f, null);
			appearance.setTexture(0, null);
		}

		if (multiTexture) {
			if (env != null) {
				envUvArr.set(0, count, envUv);
				vertices.setTexCoords(1, envUvArr, 1f / (16 << 6), null);
				appearance.setTexture(1, envTexture2D(env));
			} else {
				vertices.setTexCoords(1, null, 1f, null);
				appearance.setTexture(1, null);
			}
		}

		//A half-transparent texel has alpha 0.5, so the color key threshold is below that
		compositing.setAlphaThreshold(tex != null && keyed ? 0.25f : 0f);
		if (blend == BLEND_HALF) compositing.setBlending(CompositingMode.ALPHA);
		else if (blend == BLEND_ADD) compositing.setBlending(CompositingMode.ALPHA_ADD);
		//M3G has no subtractive blending: approximated by dst * (1 - src)
		else if (blend == BLEND_SUB) compositing.setBlending(CompositingMode.MODULATE);
		else compositing.setBlending(CompositingMode.REPLACE);

		g3d.render(vertices, indices[tris], appearance, identity);

		if (env != null && !multiTexture) {
			//Second additive pass for the sphere map
			envUvArr.set(0, count, envUv);
			vertices.setTexCoords(0, envUvArr, 1f / (16 << 6), null);
			for (int i = 0; i < count; i++) {
				col[i * 4] = col[i * 4 + 1] = col[i * 4 + 2] = (byte) 255;
			}
			colArr.set(0, count, col);
			appearance.setTexture(0, envTexture2D(env));
			compositing.setAlphaThreshold(0f);
			compositing.setBlending(CompositingMode.ALPHA_ADD);
			g3d.render(vertices, indices[tris], appearance, identity);
		}

		count = 0;
	}

	/** variant bits: 1 = color keyed, 2 = inverted (for subtractive blending) */
	Texture2D texture2D(Texture t, boolean colorKey, boolean inverted) {
		int variant = (colorKey ? 1 : 0) | (inverted ? 2 : 0);
		if (t.m3gVariants == null) t.m3gVariants = new Object[4];
		Texture2D result = (Texture2D) t.m3gVariants[variant];
		if (result == null) {
			int stride = colorKey ? 4 : 3;
			byte[] palette = new byte[256 * stride];
			for (int i = 0; i < 256; i++) {
				int color = t.origPalette[i];
				if (inverted) color = ~color;
				palette[i * stride] = (byte) (color >> 16);
				palette[i * stride + 1] = (byte) (color >> 8);
				palette[i * stride + 2] = (byte) color;
				if (colorKey) palette[i * stride + 3] = (byte) (i == 0 ? 0 : 255);
			}
			Image2D image = new Image2D(colorKey ? Image2D.RGBA : Image2D.RGB,
					t.paddedWidth, t.paddedHeight, t.bitmapData, palette);
			result = newTexture2D(image, Texture2D.FUNC_MODULATE);
			t.m3gVariants[variant] = result;
		}
		return result;
	}

	private Texture2D envTexture2D(Texture t) {
		if (t.m3gVariants == null) t.m3gVariants = new Object[4];
		Texture2D result = (Texture2D) t.m3gVariants[0];
		if (result == null) {
			byte[] rgb = new byte[t.envmapData.length * 3];
			for (int i = 0; i < t.envmapData.length; i++) {
				rgb[i * 3] = (byte) (t.envmapData[i] >> 16);
				rgb[i * 3 + 1] = (byte) (t.envmapData[i] >> 8);
				rgb[i * 3 + 2] = (byte) t.envmapData[i];
			}
			Image2D image = new Image2D(Image2D.RGB, 64, 64, rgb);
			result = newTexture2D(image, multiTexture ? Texture2D.FUNC_ADD : Texture2D.FUNC_MODULATE);
			t.m3gVariants[0] = result;
		}
		return result;
	}

	private static Texture2D newTexture2D(Image2D image, int function) {
		Texture2D texture = new Texture2D(image);
		texture.setFiltering(Texture2D.FILTER_BASE_LEVEL, Texture2D.FILTER_NEAREST);
		texture.setWrapping(Texture2D.WRAP_REPEAT, Texture2D.WRAP_REPEAT);
		texture.setBlending(function);
		return texture;
	}
}
