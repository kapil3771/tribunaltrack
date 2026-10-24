package com.tribunaltrack.workbench.api;

import com.tribunaltrack.workbench.app.CaseControlTowerService;
import com.tribunaltrack.workbench.app.MyWorkService;
import com.tribunaltrack.workbench.api.dto.WorkbenchDtos.*;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/** Each composed section applies its own live permission and existing record-scope checks. */
@RestController
@RequestMapping("/api/v1")
public class WorkbenchController {
    private final MyWorkService work;
    private final CaseControlTowerService tower;
    public WorkbenchController(MyWorkService work, CaseControlTowerService tower) { this.work = work; this.tower = tower; }
    @GetMapping("/work/me")
    @PreAuthorize("isAuthenticated()")
    public MyWork mine() { return work.load(); }
    @GetMapping("/cases/{caseId}/control-tower")
    @PreAuthorize("hasAuthority('CASE_READ')")
    public Tower caseTower(@PathVariable Long caseId) { return tower.load(caseId); }
}
