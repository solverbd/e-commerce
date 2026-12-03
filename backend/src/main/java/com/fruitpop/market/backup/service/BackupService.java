package com.fruitpop.market.backup.service;

import com.fruitpop.market.authentication.StaffPrincipal;
import java.util.Map;
import org.springframework.core.io.Resource;

public interface BackupService {

    Object list(StaffPrincipal actor);

    Object plan(Map<String, Object> b, StaffPrincipal actor) throws Exception;

    Object manual(StaffPrincipal actor, String clientAddress);

    Resource download(String id, StaffPrincipal actor);
}
