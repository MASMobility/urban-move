package com.urbanmove.identity.adapters.in.mfa;

import com.urbanmove.identity.domain.model.MfaEnrolment;

record MfaSetupBody(String secretCode, String otpauthUri, String session) {

  static MfaSetupBody of(MfaEnrolment enrolment) {
    return new MfaSetupBody(
        enrolment.secretCode(), enrolment.otpauthUri(), enrolment.session());
  }
}
