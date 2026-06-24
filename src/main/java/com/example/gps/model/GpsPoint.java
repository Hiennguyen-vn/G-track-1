package com.example.gps.model;

import com.fasterxml.jackson.annotation.JsonAlias;
import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import com.fasterxml.jackson.annotation.JsonProperty;

import java.time.OffsetDateTime;

/**
 * Mot ban ghi GPS, khop dung format JSON dau vao.
 *
 * Vi du:
 * <pre>
 * {
 *   "MaThietBiKichHoat": "96d17c98-b296-4b04-ba8b-656f3282f181",
 *   "MaDonViHC": "00175",
 *   "Imei": "861993088376094",
 *   "ViDo": 21.02118,
 *   "KinhDo": 105.79068166666667,
 *   "ThoiGian": "2026-04-28T12:45:44+00:00",
 *   "DoCao": 0,
 *   "VanToc": 0,
 *   "SoBuocChan": 10,
 *   "TrangThaiNguoi": 0,
 *   "Acc": 0,
 *   "MaCell": "0187550c",
 *   "TAC": "3ea3",
 *   "MaDoiTuong": "c214de37-269d-4786-ba1a-7b3b4ccc7bcd",
 *   "SaiSoWifi": 15.853,
 *   "DuLieuWifi": "[{\"mac\":\"B8:29:03:38:27:E8\",\"rssi\":-84,\"chn\":8}]"
 * }
 * </pre>
 *
 * LUU Y: Lop nay duoc dung de demo thuat toan tren DU LIEU MO PHONG / AN DANH.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public class GpsPoint {

    @JsonProperty("MaThietBiKichHoat")
    private String maThietBiKichHoat;

    @JsonProperty("MaDonViHC")
    private String maDonViHC;

    @JsonProperty("Imei")
    private String imei;

    /** Vi do (latitude). */
    @JsonProperty("ViDo")
    private double viDo;

    /** Kinh do (longitude). */
    @JsonProperty("KinhDo")
    private double kinhDo;

    /** Thoi gian ghi nhan (ISO-8601, co offset). Vi du: 2026-04-28T12:45:44+00:00 */
    @JsonProperty("ThoiGian")
    @JsonFormat(shape = JsonFormat.Shape.STRING, pattern = "yyyy-MM-dd'T'HH:mm:ssxxx")
    private OffsetDateTime thoiGian;

    /**
     * Do cao so voi mat bien (met). Nullable: khong phai thiet bi nao cung do duoc.
     */
    @JsonProperty("DoCao")
    private Double doCao;

    /**
     * Van toc (don vi tuy nguon, vi du km/h).
     * Nullable: mot so thiet bi khong bao cao van toc (vi du: dinh vi qua Wifi).
     */
    @JsonProperty("VanToc")
    private Double vanToc;

    @JsonProperty("SoBuocChan")
    private int soBuocChan;

    @JsonProperty("TrangThaiNguoi")
    private int trangThaiNguoi;

    @JsonProperty("Acc")
    private int acc;

    @JsonProperty("MaCell")
    private String maCell;

    @JsonProperty("TAC")
    private String tac;

    @JsonProperty("MaDoiTuong")
    private String maDoiTuong;

    /**
     * Do suy giam do chinh xac theo phuong ngang (HDOP). Cang NHO cang chinh xac.
     * Co the null neu thiet bi/du lieu khong cung cap. Khong serialize khi null.
     *
     * <p>Ho tro ca hai ten truong: "Hdop" (format cu) va "HDOP" (format thiet bi thuc).</p>
     */
    @JsonProperty("Hdop")
    @JsonAlias("HDOP")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Double hdop;

    /**
     * Chuoi JSON chua danh sach cac WiFi access point quet duoc.
     * Vi du: [{"mac":"B8:29:03:38:27:E8","rssi":-84,"chn":8}]
     * Co the null neu thiet bi khong quet WiFi tai thoi diem nay.
     */
    @JsonProperty("DuLieuWifi")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private String duLieuWifi;

    /**
     * Sai so dinh vi WiFi (met). Gia tri nho = dinh vi chinh xac hon.
     * Co the null neu khong co du lieu WiFi.
     */
    @JsonProperty("SaiSoWifi")
    @JsonInclude(JsonInclude.Include.NON_NULL)
    private Double saiSoWifi;

    public GpsPoint() {
    }

    // ----- Getters / Setters -----

    public String getMaThietBiKichHoat() {
        return maThietBiKichHoat;
    }

    public void setMaThietBiKichHoat(String maThietBiKichHoat) {
        this.maThietBiKichHoat = maThietBiKichHoat;
    }

    public String getMaDonViHC() {
        return maDonViHC;
    }

    public void setMaDonViHC(String maDonViHC) {
        this.maDonViHC = maDonViHC;
    }

    public String getImei() {
        return imei;
    }

    public void setImei(String imei) {
        this.imei = imei;
    }

    public double getViDo() {
        return viDo;
    }

    public void setViDo(double viDo) {
        this.viDo = viDo;
    }

    public double getKinhDo() {
        return kinhDo;
    }

    public void setKinhDo(double kinhDo) {
        this.kinhDo = kinhDo;
    }

    public OffsetDateTime getThoiGian() {
        return thoiGian;
    }

    public void setThoiGian(OffsetDateTime thoiGian) {
        this.thoiGian = thoiGian;
    }

    public Double getDoCao() {
        return doCao;
    }

    public void setDoCao(Double doCao) {
        this.doCao = doCao;
    }

    /**
     * Lay van toc, tra ve 0.0 neu null (tuong thich nguoc voi logic hien tai).
     * Dung {@link #getVanTocRaw()} neu can biet chinh xac la null hay 0.
     */
    public double getVanToc() {
        return vanToc != null ? vanToc : 0.0;
    }

    /** Van toc goc (co the null neu thiet bi khong bao cao). */
    public Double getVanTocRaw() {
        return vanToc;
    }

    public void setVanToc(Double vanToc) {
        this.vanToc = vanToc;
    }

    public int getSoBuocChan() {
        return soBuocChan;
    }

    public void setSoBuocChan(int soBuocChan) {
        this.soBuocChan = soBuocChan;
    }

    public int getTrangThaiNguoi() {
        return trangThaiNguoi;
    }

    public void setTrangThaiNguoi(int trangThaiNguoi) {
        this.trangThaiNguoi = trangThaiNguoi;
    }

    public int getAcc() {
        return acc;
    }

    public void setAcc(int acc) {
        this.acc = acc;
    }

    public String getMaCell() {
        return maCell;
    }

    public void setMaCell(String maCell) {
        this.maCell = maCell;
    }

    public String getTac() {
        return tac;
    }

    public void setTac(String tac) {
        this.tac = tac;
    }

    public String getMaDoiTuong() {
        return maDoiTuong;
    }

    public void setMaDoiTuong(String maDoiTuong) {
        this.maDoiTuong = maDoiTuong;
    }

    public Double getHdop() {
        return hdop;
    }

    public void setHdop(Double hdop) {
        this.hdop = hdop;
    }

    public String getDuLieuWifi() {
        return duLieuWifi;
    }

    public void setDuLieuWifi(String duLieuWifi) {
        this.duLieuWifi = duLieuWifi;
    }

    public Double getSaiSoWifi() {
        return saiSoWifi;
    }

    public void setSaiSoWifi(Double saiSoWifi) {
        this.saiSoWifi = saiSoWifi;
    }

    @Override
    public String toString() {
        return "GpsPoint{" +
                "thoiGian=" + thoiGian +
                ", viDo=" + viDo +
                ", kinhDo=" + kinhDo +
                ", vanToc=" + vanToc +
                '}';
    }
}
