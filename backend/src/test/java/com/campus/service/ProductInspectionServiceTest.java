package com.campus.service;

import com.campus.exception.GlobalException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockMultipartFile;
import java.time.LocalDateTime;
import static org.junit.jupiter.api.Assertions.*;

class ProductInspectionServiceTest {
    private final LocalDateTime now=LocalDateTime.of(2026,12,30,10,0);
    @Test void approvedExpiryUsesExclusiveEndTime(){
        assertEquals("VALID",ProductInspectionService.displayStatus("APPROVED",now.plusSeconds(1),now));
        assertEquals("EXPIRED",ProductInspectionService.displayStatus("APPROVED",now,now));
        assertEquals("EXPIRED",ProductInspectionService.displayStatus("APPROVED",now.minusHours(1),now));
    }
    @ParameterizedTest @ValueSource(strings={"PENDING","REVOKED","REJECTED"})
    void expiryNeverOverridesReviewState(String state){
        assertEquals(state,ProductInspectionService.displayStatus(state,now.minusDays(3),now));
    }
    @Test void expiredRevisionNeverReplacesValidPublication(){
        assertFalse(ProductInspectionService.mayReplace(now.plusDays(1),now,now));
        assertTrue(ProductInspectionService.mayReplace(null,now,now));
        assertTrue(ProductInspectionService.mayReplace(now,now.plusDays(2),now));
        assertTrue(ProductInspectionService.mayReplace(now.plusDays(2),now.plusDays(1),now));
    }
    @Test void renewalMustExtendOriginalPeriod(){
        assertEquals("INITIAL",ProductInspectionService.changeType(null,null,now));
        assertEquals("UPDATE",ProductInspectionService.changeType(null,now,now));
        assertEquals("RENEWAL",ProductInspectionService.changeType("RENEWAL",now,now.plusSeconds(1)));
        assertThrows(GlobalException.class,()->ProductInspectionService.changeType("RENEWAL",now,now));
        assertThrows(GlobalException.class,()->ProductInspectionService.changeType("OTHER",now,now));
    }
    @Test void rejectFalseFilesAndSharedStorage(){
        assertThrows(IllegalArgumentException.class,()->new InspectionFileStore("uploads","uploads/proofs"));
        assertThrows(GlobalException.class,()->InspectionFileStore.validate(new MockMultipartFile("file","x.png","image/png",new byte[]{1,2,3,4})));
        assertThrows(GlobalException.class,()->InspectionFileStore.validate(new MockMultipartFile("file","x.pdf","application/pdf","invalid".getBytes())));
    }
}
