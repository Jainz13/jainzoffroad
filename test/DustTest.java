package com.jainz.offroad;
import java.io.*;
/** Counts what the wheels throw up, without graphics: puffs, solid bits and clouds on each ground. java ... com.jainz.offroad.DustTest */
public class DustTest {
    public static void main(String[] a) throws Exception {
        World w = new World(); w.load(new FileInputStream("assets/world.bin")); w.setRocks(Models.rockTops(new DataInputStream(new FileInputStream("assets/rocks.bin"))));
        Object[][] T = {{"dunes", 6128f, 6350f, 12f, 0f, 0f}, {"tarmac", 3856f, 5791f, 14f, 0f, 0f}, {"tarmac, sliding", 3856f, 5791f, 10f, 9f, 0f}, {"tarmac in rain", 3856f, 5791f, 14f, 0f, 1f}, {"marsh", 2144f, 5930f, 12f, 0f, 0f}, {"snow", 5176f, 2269f, 10f, 0f, 0f}};
        for (Object[] t : T) for (int most : new int[]{0, 110}) {
            float x = (Float) t[1], z = (Float) t[2]; w.centre(x, z, true); w.install(1000); w.wipe(); w.rainWet = (Float) t[5]; Vehicle v = new Vehicle(w, Spec.all()[0]); v.place(x, z, 0); for (int i = 0; i < 240; i++) v.step(); float V = (Float) t[3]; for (int i = 0; i < 3; i++) v.v[i] = v.m[8 - 2 + i] * V + v.m[i] * (Float) t[4]; for (int i = 0; i < 4; i++) v.spin[i] = V / v.s.R;
            Particles p = new Particles(w); p.most = most; int[] top = new int[3]; long ns = 0; for (int f = 0; f < 180; f++) { for (int k = 0; k < 4; k++) v.step(); long n0 = System.nanoTime(); p.wheels(v, 1 / 60f); p.step(1 / 60f); ns += System.nanoTime() - n0; int[] c = new int[3]; for (int i = 0; i < p.n; i++) c[(int) p.a[i * Particles.SZ + 14]]++; for (int k = 0; k < 3; k++) top[k] = Math.max(top[k], c[k]); }
            System.out.printf("%-16s limit %3d: at most %3d puffs, %3d bits, %3d clouds, dust on car %.3f, %.3f ms a frame, end speed %.0f km/h%n", t[0], most, top[0], top[1], top[2], p.dusty, ns / 180e6, v.speed() * 3.6f);
            if (top[2] > most) throw new IllegalStateException("too many clouds");
        }
    }
}
