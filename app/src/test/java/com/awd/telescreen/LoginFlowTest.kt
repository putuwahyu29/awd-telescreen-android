package com.awd.telescreen

import com.awd.telescreen.data.LoginAction
import com.awd.telescreen.data.LoginAuthKind
import com.awd.telescreen.data.LoginFlow
import com.awd.telescreen.data.LoginMethod
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LoginFlowTest {

    @Test
    fun defaultTabIsQrOnTvAndPhoneOnPhone() {
        assertEquals(LoginMethod.QR, LoginFlow.defaultMethod(isTv = true))
        assertEquals(LoginMethod.PHONE, LoginFlow.defaultMethod(isTv = false))
    }

    @Test
    fun qrIsOnlyRequestedFromWaitPhone() {
        assertEquals(
            LoginAction.REQUEST_QR,
            LoginFlow.onSelectMethod(LoginMethod.QR, LoginAuthKind.WAIT_PHONE)
        )
        assertEquals(
            LoginAction.QR_ALREADY_ACTIVE,
            LoginFlow.onSelectMethod(LoginMethod.QR, LoginAuthKind.WAIT_QR)
        )
        assertEquals(
            LoginAction.QUEUE_QR,
            LoginFlow.onSelectMethod(LoginMethod.QR, LoginAuthKind.CONNECTING)
        )
    }

    @Test
    fun switchingFromQrToPhoneRestartsClient() {
        // Inti bug: QR terlanjur diminta -> state WaitQr -> nomor HP
        // ditolak TDLib. Jalan keluarnya restart klien pra-login.
        assertEquals(
            LoginAction.RESTART_FOR_PHONE,
            LoginFlow.onSelectMethod(LoginMethod.PHONE, LoginAuthKind.WAIT_QR)
        )
        assertEquals(
            LoginAction.RESTART_FOR_PHONE,
            LoginFlow.onSubmitPhone(LoginAuthKind.WAIT_QR)
        )
        assertEquals(
            LoginAction.PHONE_READY,
            LoginFlow.onSelectMethod(LoginMethod.PHONE, LoginAuthKind.WAIT_PHONE)
        )
    }

    @Test
    fun submitPhoneQueuesWhileConnectingAndSubmitsWhenReady() {
        assertEquals(
            LoginAction.QUEUE_PHONE,
            LoginFlow.onSubmitPhone(LoginAuthKind.CONNECTING)
        )
        assertEquals(
            LoginAction.SUBMIT_PHONE,
            LoginFlow.onSubmitPhone(LoginAuthKind.WAIT_PHONE)
        )
        // Ganti nomor sesudah kode terkirim tetap sah menurut TDLib.
        assertEquals(
            LoginAction.SUBMIT_PHONE,
            LoginFlow.onSubmitPhone(LoginAuthKind.WAIT_CODE)
        )
        assertEquals(
            LoginAction.NOT_ALLOWED,
            LoginFlow.onSubmitPhone(LoginAuthKind.READY)
        )
    }

    @Test
    fun switchingFromCodeToQrRestartsAndRefreshQrRestarts() {
        assertEquals(
            LoginAction.RESTART_FOR_QR,
            LoginFlow.onSelectMethod(LoginMethod.QR, LoginAuthKind.WAIT_CODE)
        )
        assertEquals(
            LoginAction.RESTART_FOR_QR,
            LoginFlow.onRefreshQr(LoginAuthKind.WAIT_QR)
        )
        assertEquals(
            LoginAction.REQUEST_QR,
            LoginFlow.onRefreshQr(LoginAuthKind.WAIT_PHONE)
        )
    }

    @Test
    fun codeAndPasswordOnlyInTheirOwnStates() {
        assertTrue(LoginFlow.canSubmitCode(LoginAuthKind.WAIT_CODE))
        assertFalse(LoginFlow.canSubmitCode(LoginAuthKind.WAIT_QR))
        assertTrue(LoginFlow.canSubmitPassword(LoginAuthKind.WAIT_PASSWORD))
        assertFalse(LoginFlow.canSubmitPassword(LoginAuthKind.WAIT_CODE))
    }
}
