package cu.chavito.ussd

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AuthenticationSmsTest {
    @Test fun recognizesObservedSuccessAndAccents() {
        assertTrue(AuthenticationSms.isMetropolitanoSuccess("PAGOxMOVIL", "Usted se ha autenticado en la plataforma de pagos moviles, en el Banco Metropolitano, puede comenzar a utilizar nuestros servicios de pagos a traves del movil"))
        assertTrue(AuthenticationSms.isMetropolitanoSuccess("pagoxmovil", "Usted se ha autenticado en la plataforma de pagos móviles, en el Banco Metropolitano"))
    }
    @Test fun recognizesAlreadyAuthenticatedWithoutAssumingTheBank() {
        assertTrue(AuthenticationSms.isAlreadyAuthenticated("Usted ya se encuentra autenticado en el sistema"))
        assertTrue(AuthenticationSms.isAlreadyAuthenticated("  USTED YA SE ENCUENTRA AUTENTICADO EN EL SISTEMA.  "))
        assertFalse(AuthenticationSms.isAlreadyAuthenticated("Usted no se encuentra autenticado en el sistema"))
        assertTrue(AuthenticationSms.isKnownSender("PAGOxMOVIL"))
        assertFalse(AuthenticationSms.isKnownSender("desconocido"))
    }
    @Test fun ignoresOtherSendersBanksAndFailures() {
        assertFalse(AuthenticationSms.isMetropolitanoSuccess("desconocido", "Usted se ha autenticado en la plataforma de pagos moviles, en el Banco Metropolitano"))
        assertFalse(AuthenticationSms.isMetropolitanoSuccess("PAGOxMOVIL", "Usted se ha autenticado en la plataforma de pagos moviles, en el Banco BPA"))
        assertFalse(AuthenticationSms.isMetropolitanoSuccess("PAGOxMOVIL", "No pudo autenticarse en el Banco Metropolitano"))
    }
}
