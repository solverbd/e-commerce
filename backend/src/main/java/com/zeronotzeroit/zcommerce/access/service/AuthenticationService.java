package com.zeronotzeroit.zcommerce.access.service;

import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import com.zeronotzeroit.zcommerce.model.SessionGrant;
import java.util.Map;

public interface AuthenticationService {
    SessionGrant login(Map<String, Object> credentials, String clientAddress);
    SessionGrant deskLogin(Map<String, Object> credentials, String clientAddress);
    void logout(StaffPrincipal principal);
}
