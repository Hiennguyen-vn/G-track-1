package com.example.gps.algo;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class KalmanFilterCVTest {

    @Test
    void convergesTowardConstantMeasurement() {
        KalmanFilterCV kf = new KalmanFilterCV(0.01);
        kf.initialize(0.0, 64.0, 100.0); // bat dau lech xa (0) so voi gia tri that (100)

        double r = 64.0; // do_do 8m
        for (int i = 0; i < 50; i++) {
            kf.predict(10.0);
            kf.update(100.0, r);
        }
        // Sau nhieu phep do hang so 100, vi tri uoc luong phai tien gan 100.
        assertTrue(Math.abs(kf.getPosition() - 100.0) < 1.0,
                "Vi tri phai hoi tu ve ~100, thuc te = " + kf.getPosition());
    }

    @Test
    void smoothsAlternatingNoise() {
        // Gia tri that = 0, do bi nhieu xen ke +10/-10.
        KalmanFilterCV kf = new KalmanFilterCV(0.001);
        kf.initialize(0.0, 64.0, 100.0);

        double maxAbs = 0.0;
        for (int i = 0; i < 60; i++) {
            kf.predict(10.0);
            double z = (i % 2 == 0) ? 10.0 : -10.0;
            kf.update(z, 64.0);
            if (i > 20) {
                maxAbs = Math.max(maxAbs, Math.abs(kf.getPosition()));
            }
        }
        // Dau ra da lam tron phai dao dong nho hon bien do nhieu (10).
        assertTrue(maxAbs < 5.0,
                "Bien do dau ra sau lam tron phai < 5 (nhieu goc = 10), thuc te = " + maxAbs);
    }
}
