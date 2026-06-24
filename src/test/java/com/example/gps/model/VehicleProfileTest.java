package com.example.gps.model;

import com.example.gps.service.FrequentPlacesPipeline;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests cho {@link VehicleProfile}.
 *
 * Kiem tra:
 * - Moi profile chuyen doi sang Params hop le (khong null, gia tri duong)
 * - Cac gia tri dac trung: TAU_HOA co maxSpeed > O_TO > XE_MAY > MAC_DINH
 * - toParams() nhat quan voi cac hang so enum
 */
class VehicleProfileTest {

    @Test
    void allProfiles_toParams_returnsNonNull() {
        for (VehicleProfile profile : VehicleProfile.values()) {
            FrequentPlacesPipeline.Params params = profile.toParams();
            assertNotNull(params, profile.name() + " phai tra ve Params khong null");
        }
    }

    @Test
    void allProfiles_toParams_allValuesPositive() {
        for (VehicleProfile profile : VehicleProfile.values()) {
            FrequentPlacesPipeline.Params p = profile.toParams();
            assertTrue(p.maxHdop() > 0,
                    profile.name() + ": maxHdop phai > 0");
            assertTrue(p.maxSpeedMps() > 0,
                    profile.name() + ": maxSpeedMps phai > 0");
            assertTrue(p.kfProcessNoise() > 0,
                    profile.name() + ": kfProcessNoise phai > 0");
            assertTrue(p.kfMeasurementStd() > 0,
                    profile.name() + ": kfMeasurementStd phai > 0");
            assertTrue(p.spDistMeters() > 0,
                    profile.name() + ": spDistMeters phai > 0");
            assertTrue(p.spTimeSeconds() > 0,
                    profile.name() + ": spTimeSeconds phai > 0");
            assertTrue(p.dbscanEpsMeters() > 0,
                    profile.name() + ": dbscanEpsMeters phai > 0");
            assertTrue(p.dbscanMinPts() >= 1,
                    profile.name() + ": dbscanMinPts phai >= 1");
        }
    }

    @Test
    void speedThresholds_increasingByVehicleType() {
        // TAU_HOA > O_TO > XE_MAY >= MAC_DINH
        double speedMacDinh = VehicleProfile.MAC_DINH.toParams().maxSpeedMps();
        double speedXeMay   = VehicleProfile.XE_MAY.toParams().maxSpeedMps();
        double speedOTo     = VehicleProfile.O_TO.toParams().maxSpeedMps();
        double speedTauHoa  = VehicleProfile.TAU_HOA.toParams().maxSpeedMps();

        assertTrue(speedXeMay >= speedMacDinh,
                "XE_MAY phai co maxSpeedMps >= MAC_DINH");
        assertTrue(speedOTo > speedXeMay,
                "O_TO phai co maxSpeedMps > XE_MAY");
        assertTrue(speedTauHoa > speedOTo,
                "TAU_HOA phai co maxSpeedMps > O_TO");
    }

    @Test
    void tauHoa_hasHigherHdopTolerance() {
        // Tau hoa di qua ham nen cho phep HDOP xau hon
        double hdopMacDinh = VehicleProfile.MAC_DINH.toParams().maxHdop();
        double hdopTauHoa  = VehicleProfile.TAU_HOA.toParams().maxHdop();
        assertTrue(hdopTauHoa >= hdopMacDinh,
                "TAU_HOA phai co maxHdop >= MAC_DINH (cho phep tin hieu GPS xau hon trong ham)");
    }

    @Test
    void tauHoa_hasLargerStayRadius() {
        // Ga tau dai hon quy tac dung chan nguoi
        double spMacDinh = VehicleProfile.MAC_DINH.toParams().spDistMeters();
        double spTauHoa  = VehicleProfile.TAU_HOA.toParams().spDistMeters();
        assertTrue(spTauHoa > spMacDinh,
                "TAU_HOA phai co spDistMeters > MAC_DINH (phu hop chieu dai ga tau)");
    }

    @Test
    void tauHoa_hasLargerClusterRadius() {
        // Khu vuc ga tau rong hon khu vuc nha rieng/quan ca phe
        double epsOTo    = VehicleProfile.O_TO.toParams().dbscanEpsMeters();
        double epsTauHoa = VehicleProfile.TAU_HOA.toParams().dbscanEpsMeters();
        assertTrue(epsTauHoa > epsOTo,
                "TAU_HOA phai co dbscanEpsMeters > O_TO");
    }

    @Test
    void macDinh_matchesParamsDefaults() {
        // MAC_DINH phai nhat quan voi Params.defaults()
        FrequentPlacesPipeline.Params fromProfile  = VehicleProfile.MAC_DINH.toParams();
        FrequentPlacesPipeline.Params fromDefaults = FrequentPlacesPipeline.Params.defaults();

        assertEquals(fromDefaults.maxHdop(),        fromProfile.maxHdop(),        1e-9);
        assertEquals(fromDefaults.maxSpeedMps(),    fromProfile.maxSpeedMps(),    1e-9);
        assertEquals(fromDefaults.kfProcessNoise(), fromProfile.kfProcessNoise(), 1e-9);
        assertEquals(fromDefaults.kfMeasurementStd(), fromProfile.kfMeasurementStd(), 1e-9);
        assertEquals(fromDefaults.spDistMeters(),   fromProfile.spDistMeters(),   1e-9);
        assertEquals(fromDefaults.spTimeSeconds(),  fromProfile.spTimeSeconds());
        assertEquals(fromDefaults.dbscanEpsMeters(), fromProfile.dbscanEpsMeters(), 1e-9);
        assertEquals(fromDefaults.dbscanMinPts(),   fromProfile.dbscanMinPts());
    }

    @Test
    void getters_matchToParamsValues() {
        // Kiem tra cac getter cua enum nhat quan voi gia tri trong toParams()
        for (VehicleProfile profile : VehicleProfile.values()) {
            FrequentPlacesPipeline.Params p = profile.toParams();
            assertEquals(p.maxHdop(),          profile.getMaxHdop(),          1e-9);
            assertEquals(p.maxSpeedMps(),      profile.getMaxSpeedMps(),      1e-9);
            assertEquals(p.kfProcessNoise(),   profile.getKfProcessNoise(),   1e-9);
            assertEquals(p.kfMeasurementStd(), profile.getKfMeasurementStd(), 1e-9);
            assertEquals(p.spDistMeters(),     profile.getSpDistMeters(),     1e-9);
            assertEquals(p.spTimeSeconds(),    profile.getSpTimeSeconds());
            assertEquals(p.dbscanEpsMeters(),  profile.getDbscanEpsMeters(),  1e-9);
            assertEquals(p.dbscanMinPts(),     profile.getDbscanMinPts());
        }
    }
}
