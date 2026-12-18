package com.demo.app.service.other;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

public class FeeServiceDepositSignTest {

    @Test
    public void refundIsAlwaysStoredNegative() {
        assertEquals(Integer.valueOf(-500), FeeService.normalizeDepositSign("退費", 500));
        // 編輯畫面帶出的是已存的負數，再存一次不可翻成正數
        assertEquals(Integer.valueOf(-300), FeeService.normalizeDepositSign("退費", -300));
        assertEquals(Integer.valueOf(0), FeeService.normalizeDepositSign("退費", 0));
    }

    @Test
    public void otherTypesAreUntouched() {
        assertEquals(Integer.valueOf(1000), FeeService.normalizeDepositSign("儲值", 1000));
        assertEquals(Integer.valueOf(-200), FeeService.normalizeDepositSign("扣款", -200));
        assertEquals(Integer.valueOf(500), FeeService.normalizeDepositSign(null, 500));
        assertNull(FeeService.normalizeDepositSign("退費", null));
    }
}
