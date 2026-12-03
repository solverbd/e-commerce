package com.fruitpop.market.reports.service;

import com.fruitpop.market.authentication.StaffPrincipal;
import java.util.Map;

public interface ReportService {

    Object list(StaffPrincipal actor);

    Object report(String id, Map<String, String> q, StaffPrincipal actor);
}
