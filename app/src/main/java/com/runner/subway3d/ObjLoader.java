package com.runner.subway3d;

import android.content.Context;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import java.util.ArrayList;
import java.util.List;

public class ObjLoader {
    public FloatBuffer vertexBuffer, normalBuffer, uvBuffer;
    public int vertexCount = 0;

    public static ObjLoader loadFromAsset(Context context, String fileName) {
        try {
            BufferedReader reader = new BufferedReader(new InputStreamReader(context.getAssets().open(fileName)));
            List<Float> vList = new ArrayList<>(), vtList = new ArrayList<>(), vnList = new ArrayList<>();
            List<Float> finalV = new ArrayList<>(), finalVt = new ArrayList<>(), finalVn = new ArrayList<>();
            String line;
            while ((line = reader.readLine()) != null) {
                String[] p = line.trim().split("\\s+");
                if (p.length == 0) continue;
                if (p[0].equals("v") && p.length >= 4) {
                    vList.add(Float.parseFloat(p[1])); vList.add(Float.parseFloat(p[2])); vList.add(Float.parseFloat(p[3]));
                } else if (p[0].equals("vt") && p.length >= 3) {
                    vtList.add(Float.parseFloat(p[1])); vtList.add(1.0f - Float.parseFloat(p[2]));
                } else if (p[0].equals("vn") && p.length >= 4) {
                    vnList.add(Float.parseFloat(p[1])); vnList.add(Float.parseFloat(p[2])); vnList.add(Float.parseFloat(p[3]));
                } else if (p[0].equals("f") && p.length >= 4) {
                    for (int i = 1; i <= p.length - 3; i++) {
                        addFace(p[1], vList, vtList, vnList, finalV, finalVt, finalVn);
                        addFace(p[i + 1], vList, vtList, vnList, finalV, finalVt, finalVn);
                        addFace(p[i + 2], vList, vtList, vnList, finalV, finalVt, finalVn);
                    }
                }
            }
            reader.close();
            if (finalV.isEmpty()) return null;
            ObjLoader mesh = new ObjLoader();
            mesh.vertexCount = finalV.size() / 3;
            mesh.vertexBuffer = toBuffer(finalV);
            mesh.uvBuffer = toBuffer(finalVt);
            mesh.normalBuffer = toBuffer(finalVn);
            return mesh;
        } catch (Exception e) { return null; }
    }

    private static void addFace(String tok, List<Float> vL, List<Float> vtL, List<Float> vnL, List<Float> fV, List<Float> fVt, List<Float> fVn) {
        String[] idx = tok.split("/");
        int vi = (Integer.parseInt(idx[0]) - 1) * 3;
        fV.add(vL.get(vi)); fV.add(vL.get(vi + 1)); fV.add(vL.get(vi + 2));
        if (idx.length > 1 && !idx[1].isEmpty() && !vtL.isEmpty()) {
            int ti = (Integer.parseInt(idx[1]) - 1) * 2;
            fVt.add(vtL.get(ti)); fVt.add(vtL.get(ti + 1));
        } else { fVt.add(0f); fVt.add(0f); }
        if (idx.length > 2 && !idx[2].isEmpty() && !vnL.isEmpty()) {
            int ni = (Integer.parseInt(idx[2]) - 1) * 3;
            fVn.add(vnL.get(ni)); fVn.add(vnL.get(ni + 1)); fVn.add(vnL.get(ni + 2));
        } else { fVn.add(0f); fVn.add(1f); fVn.add(0f); }
    }

    private static FloatBuffer toBuffer(List<Float> list) {
        ByteBuffer bb = ByteBuffer.allocateDirect(list.size() * 4);
        bb.order(ByteOrder.nativeOrder());
        FloatBuffer fb = bb.asFloatBuffer();
        for (float f : list) fb.put(f);
        fb.position(0);
        return fb;
    }
}
