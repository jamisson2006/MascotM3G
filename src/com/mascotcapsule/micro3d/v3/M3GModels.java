/*
 * MIT License
 * Copyright (c) 2026 Jamisson Tavares
 * Mirrors MascotCapsule figures as retained M3G scene nodes.
 */
package com.mascotcapsule.micro3d.v3;

import javax.microedition.m3g.*;

/**
 * Each drawn Figure gets a Group of textured Meshes in model space, posed like the last draw.
 * The static array keeps them reachable, so tools such as KEmulator's M3G View can list them.
 */
final class M3GModels {
	static Group[] nodes = new Group[16];
	static int count;

	private static final class Model {
		Group group = new Group();
		//Per mesh: positions and the figure vertex index behind every corner
		VertexArray[] positions;
		int[][] corners;
		//What the model was built and posed with
		Texture[] textures;
		int textureIndex, pattern, frame;
		Object action;
		short[] xyz;
	}

	static void update(M3GRenderer renderer, Figure f) {
		Model m = (Model) f.m3gModel;
		if (m == null) {
			m = new Model();
			f.m3gModel = m;
			if (count == nodes.length) {
				Group[] grown = new Group[count * 2];
				System.arraycopy(nodes, 0, grown, 0, count);
				nodes = grown;
			}
			m.group.setUserID(count);
			nodes[count++] = m.group;
		}

		Texture first = f.getTexture();
		if (first == null && f.textures != null) first = f.textures[0];
		boolean rebuilt = false;
		if (m.positions == null || m.textures == null || m.textures[0] != first
				|| m.textureIndex != f.textureIndex || m.pattern != f.selectedPattern) {
			build(renderer, f, m);
			m.textures = new Texture[] {first};
			m.textureIndex = f.textureIndex;
			m.pattern = f.selectedPattern;
			rebuilt = true;
		}

		if (rebuilt || m.action != f.activeAction || m.frame != f.actionFrame) {
			m.action = f.activeAction;
			m.frame = f.actionFrame;
			pose(f, m);
		}
	}

	private static void build(M3GRenderer renderer, Figure f, Model m) {
		while (m.group.getChildCount() > 0) m.group.removeChild(m.group.getChild(0));

		//Slot 0 is flat colored polygons, slot i is texture i - 1. Two variants: opaque and color keyed
		int slots = 1 + (f.textures == null ? 0 : f.textures.length);
		m.positions = new VertexArray[slots * 2];
		m.corners = new int[slots * 2][];

		for (int key = 0; key < slots * 2; key++) {
			int slot = key >> 1;
			boolean keyed = (key & 1) != 0;
			int n = collect(f, slot, keyed, null, null, null);
			if (n == 0 || n > 65535) continue;

			int[] corners = new int[n];
			short[] uv = slot > 0 ? new short[n * 2] : null;
			byte[] rgb = slot == 0 ? new byte[n * 3] : null;
			collect(f, slot, keyed, corners, uv, rgb);

			VertexArray pos = new VertexArray(n, 3, 2);
			VertexBuffer vb = new VertexBuffer();
			vb.setPositions(pos, 1f, null);
			Appearance appearance = new Appearance();
			PolygonMode polygonMode = new PolygonMode();
			polygonMode.setCulling(PolygonMode.CULL_NONE);
			appearance.setPolygonMode(polygonMode);

			if (slot == 0) {
				VertexArray colors = new VertexArray(n, 3, 1);
				colors.set(0, n, rgb);
				vb.setColors(colors);
			} else {
				Texture tex = f.textures[f.textureIndex >= 0 ? f.textureIndex : slot - 1];
				VertexArray coords = new VertexArray(n, 2, 2);
				coords.set(0, n, uv);
				vb.setTexCoords(0, coords, 1f / (1 << tex.widthBit), null);
				Texture2D t = renderer.texture2D(tex, keyed, false);
				t.setScale(1f, (float) tex.paddedWidth / tex.paddedHeight, 1f);
				appearance.setTexture(0, t);
				if (keyed) {
					CompositingMode compositing = new CompositingMode();
					compositing.setAlphaThreshold(0.5f);
					appearance.setCompositingMode(compositing);
				}
			}

			int[] lengths = new int[n / 3];
			for (int i = 0; i < lengths.length; i++) lengths[i] = 3;
			m.group.addChild(new Mesh(vb, new TriangleStripArray(0, lengths), appearance));
			m.positions[key] = pos;
			m.corners[key] = corners;
		}
	}

	/** Returns the number of corners, filling the arrays when they are not null. */
	private static int collect(Figure f, int slot, boolean keyed, int[] corners, short[] uv, byte[] rgb) {
		int n = 0;
		for (int p = 0; p < f.patterns.length; p++) {
			int bits = p == 0 ? 0 : 1 << p; //Same rule as the renderer
			if ((bits & f.selectedPattern) != bits) continue;

			int[][] pattern = f.patterns[p];
			int t = slot;
			if (slot > 0 && f.textureIndex >= 0) {
				if (slot - 1 != f.textureIndex) continue;
				t = 1;
			}
			if (t >= pattern.length) continue;

			for (int quad = 0; quad < 2; quad++) {
				short[] polys = slot == 0 ? (quad == 0 ? f.polyC3 : f.polyC4) : (quad == 0 ? f.polyT3 : f.polyT4);
				if (polys == null) continue;
				int stride = slot == 0 ? (quad == 0 ? Figure.TRI_C_STRIDE : Figure.QUAD_C_STRIDE)
						: (quad == 0 ? Figure.TRI_T_STRIDE : Figure.QUAD_T_STRIDE);
				int vertexBase = slot == 0 ? 2 : 1;
				int sides = quad == 0 ? 3 : 4;

				int offset = pattern[t][quad] * stride;
				int end = offset + pattern[t][quad + 2] * stride;
				for (; offset < end; offset += stride) {
					if (((polys[offset] & Figure.MAT_COLORKEY) != 0) != keyed) continue;
					//A quad a, b, c, d is the triangles abc and dcb
					for (int k = 0; k < (quad == 0 ? 3 : 6); k++) {
						int corner = k < 3 ? k : 6 - k;
						if (corners != null) {
							corners[n] = polys[offset + vertexBase + corner] & 0xffff;
							if (uv != null) {
								int packed = polys[offset + vertexBase + sides + corner];
								uv[n * 2] = (short) ((packed >> 8) & 0xff);
								uv[n * 2 + 1] = (short) (packed & 0xff);
							} else {
								int color = f.colors[polys[offset + 1] & 0xff];
								rgb[n * 3] = (byte) (color >> 16);
								rgb[n * 3 + 1] = (byte) (color >> 8);
								rgb[n * 3 + 2] = (byte) color;
							}
						}
						n++;
					}
				}
			}
		}
		return n;
	}

	private static void pose(Figure f, Model m) {
		if (m.xyz == null) m.xyz = new short[f.numVertices * 3];
		AffineTrans[] trans = new AffineTrans[f.bones.length];
		for (int b = 0; b < f.bones.length; b++) {
			trans[b] = new AffineTrans();
			f.updateBoneTrans(b, null, trans);
			AffineTrans a = trans[b];
			Figure.Bone bone = f.bones[b];
			for (int v = bone.startVertex, e = v + bone.numVertices; v < e; v++) {
				int x = f.vertices[v * 3], y = f.vertices[v * 3 + 1], z = f.vertices[v * 3 + 2];
				m.xyz[v * 3] = (short) (((a.m00 * x + a.m01 * y + a.m02 * z) >> 12) + a.m03);
				m.xyz[v * 3 + 1] = (short) (((a.m10 * x + a.m11 * y + a.m12 * z) >> 12) + a.m13);
				m.xyz[v * 3 + 2] = (short) (((a.m20 * x + a.m21 * y + a.m22 * z) >> 12) + a.m23);
			}
		}

		for (int key = 0; key < m.positions.length; key++) {
			int[] corners = m.corners[key];
			if (corners == null) continue;
			short[] out = new short[corners.length * 3];
			for (int i = 0; i < corners.length; i++) {
				System.arraycopy(m.xyz, corners[i] * 3, out, i * 3, 3);
			}
			m.positions[key].set(0, corners.length, out);
		}
	}
}
