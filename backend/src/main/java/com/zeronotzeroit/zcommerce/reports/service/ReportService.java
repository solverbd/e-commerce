package com.zeronotzeroit.zcommerce.reports.service;

import com.zeronotzeroit.zcommerce.authentication.StaffPrincipal;
import java.util.Map;

public interface ReportService {

    Object list(StaffPrincipal actor);

    Object generate(String id, Map<String,String> query, String requestKey, StaffPrincipal actor);

    Object report(String id, Map<String, String> q, StaffPrincipal actor);
}
