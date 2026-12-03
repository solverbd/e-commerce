package com.fruitpop.market.access.service;

import com.fruitpop.market.authentication.StaffPrincipal;
import com.fruitpop.market.model.SessionGrant;
import java.util.Map;

public interface AuthenticationService {
    SessionGrant login(Map<String, Object> credentials, String clientAddress);
    SessionGrant deskLogin(Map<String, Object> credentials, String clientAddress);
    void logout(StaffPrincipal principal);
}
