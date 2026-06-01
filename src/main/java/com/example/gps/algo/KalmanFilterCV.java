package com.example.gps.algo;

/**
 * Bo loc Kalman 1 chieu theo mo hinh VAN TOC KHONG DOI (constant velocity).
 *
 * <p>Trang thai: x = [vi_tri, van_toc]^T (don vi: met, met/giay).
 * Do (measurement): chi do duoc vi tri (z).</p>
 *
 * <p>Vi mo hinh vi tri theo truc Dong va truc Bac la DOC LAP nhau (khong co
 * thanh phan cheo trong mo hinh van toc khong doi), ta chay HAI bo loc 1 chieu
 * doc lap (mot cho truc Dong, mot cho truc Bac) thay vi mot bo loc 4 trang thai.
 * Cach nay don gian, khong can dao ma tran 4x4 ma ket qua tuong duong.</p>
 *
 * <p>Cong thuc:
 * <pre>
 *   Du doan (predict, buoc thoi gian dt):
 *     F = [[1, dt], [0, 1]]
 *     x = F x
 *     P = F P F^T + Q
 *   Cap nhat (update, do z):
 *     y = z - H x          (H = [1, 0])
 *     S = H P H^T + r
 *     K = P H^T / S
 *     x = x + K y
 *     P = (I - K H) P
 * </pre>
 * Q duoc tinh theo mo hinh "nhieu gia toc trang" voi mat do pho q (m^2/s^3).</p>
 */
public class KalmanFilterCV {

    /** Mat do pho cua nhieu qua trinh (m^2/s^3). Cang lon -> tin do do nhieu, bam sat do hon. */
    private final double q;

    // Trang thai
    private double pos;   // vi tri (m)
    private double vel;   // van toc (m/s)

    // Hiep phuong sai P = [[p00, p01], [p10, p11]]
    private double p00;
    private double p01;
    private double p10;
    private double p11;

    private boolean initialized = false;

    /**
     * @param processNoise mat do pho nhieu qua trinh q (m^2/s^3)
     */
    public KalmanFilterCV(double processNoise) {
        this.q = processNoise;
    }

    /**
     * Khoi tao trang thai tu phep do dau tien.
     *
     * @param firstPosition   vi tri do duoc dau tien (m)
     * @param posVariance     phuong sai vi tri ban dau (m^2), thuong = r
     * @param velVariance     phuong sai van toc ban dau (m/s)^2 (de lon vi chua biet)
     */
    public void initialize(double firstPosition, double posVariance, double velVariance) {
        this.pos = firstPosition;
        this.vel = 0.0;
        this.p00 = posVariance;
        this.p01 = 0.0;
        this.p10 = 0.0;
        this.p11 = velVariance;
        this.initialized = true;
    }

    public boolean isInitialized() {
        return initialized;
    }

    /**
     * Buoc du doan voi khoang thoi gian dt (giay).
     */
    public void predict(double dt) {
        // x = F x
        pos = pos + vel * dt;
        // vel khong doi

        // P = F P F^T  (F = [[1, dt],[0,1]])
        double newP00 = p00 + dt * (p01 + p10) + dt * dt * p11;
        double newP01 = p01 + dt * p11;
        double newP10 = p10 + dt * p11;
        double newP11 = p11;

        // + Q (mo hinh nhieu gia toc trang)
        double dt2 = dt * dt;
        double dt3 = dt2 * dt;
        double dt4 = dt3 * dt;
        newP00 += q * dt4 / 4.0;
        newP01 += q * dt3 / 2.0;
        newP10 += q * dt3 / 2.0;
        newP11 += q * dt2;

        p00 = newP00;
        p01 = newP01;
        p10 = newP10;
        p11 = newP11;
    }

    /**
     * Buoc cap nhat voi phep do vi tri z (m) va phuong sai do r (m^2).
     */
    public void update(double z, double r) {
        // y = z - H x  (H = [1, 0])
        double y = z - pos;
        // S = P00 + r
        double s = p00 + r;
        // K = [P00/S, P10/S]
        double k0 = p00 / s;
        double k1 = p10 / s;

        // x = x + K y
        pos = pos + k0 * y;
        vel = vel + k1 * y;

        // P = (I - K H) P, voi K H = [[k0, 0], [k1, 0]]
        double newP00 = (1 - k0) * p00;
        double newP01 = (1 - k0) * p01;
        double newP10 = p10 - k1 * p00;
        double newP11 = p11 - k1 * p01;

        p00 = newP00;
        p01 = newP01;
        p10 = newP10;
        p11 = newP11;
    }

    public double getPosition() {
        return pos;
    }

    public double getVelocity() {
        return vel;
    }
}
