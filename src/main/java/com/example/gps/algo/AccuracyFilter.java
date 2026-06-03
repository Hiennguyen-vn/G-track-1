package com.example.gps.algo;

import com.example.gps.model.GpsPoint;

import java.util.ArrayList;
import java.util.List;

/**
 * Loc theo DO CHINH XAC (HDOP) - buoc lam sach "Tang 1".
 *
 * <p>HDOP (Horizontal Dilution of Precision) cang NHO cang chinh xac. Cac ban
 * ghi co HDOP vuot nguong (vi du &gt; 5) thuong la dinh vi kem (trong nha, ham,
 * nhieu nha cao tang...) -> nen loai truoc khi lam tron/phat hien diem dung.</p>
 *
 * <p>Diem khong co HDOP (null) duoc XU LY theo {@code dropUnknown}:
 * mac dinh giu lai (vi khong co co so de loai). Voi du lieu that co HDOP day du,
 * day la buoc loc re va hieu qua nhat.</p>
 */
public class AccuracyFilter {

    /** Nguong HDOP toi da chap nhan. Vuot nguong -> loai. */
    private final double maxHdop;

    /** Co loai diem khong co HDOP (null) hay khong. */
    private final boolean dropUnknown;

    private int removedCount = 0;

    public AccuracyFilter(double maxHdop) {
        this(maxHdop, false);
    }

    /**
     * @param maxHdop     nguong HDOP toi da chap nhan (vi du 5.0)
     * @param dropUnknown true -> loai luon diem khong co HDOP; false -> giu lai
     */
    public AccuracyFilter(double maxHdop, boolean dropUnknown) {
        this.maxHdop = maxHdop;
        this.dropUnknown = dropUnknown;
    }

    /** So diem da bi loai o lan goi {@link #filter(List)} gan nhat. */
    public int getRemovedCount() {
        return removedCount;
    }

    /**
     * @param input danh sach diem GPS
     * @return danh sach diem MOI da loai cac ban ghi do chinh xac kem
     *         (giu nguyen thu tu, khong sua doi input)
     */
    public List<GpsPoint> filter(List<GpsPoint> input) {
        removedCount = 0;
        List<GpsPoint> result = new ArrayList<>();
        if (input == null) {
            return result;
        }
        for (GpsPoint p : input) {
            Double hdop = p.getHdop();
            if (hdop == null) {
                if (dropUnknown) {
                    removedCount++;
                } else {
                    result.add(p);
                }
                continue;
            }
            if (hdop > maxHdop) {
                removedCount++; // do chinh xac kem -> loai
            } else {
                result.add(p);
            }
        }
        return result;
    }
}
