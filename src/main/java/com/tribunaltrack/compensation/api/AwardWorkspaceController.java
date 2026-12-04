package com.tribunaltrack.compensation.api;

import com.tribunaltrack.compensation.api.dto.*;
import com.tribunaltrack.compensation.app.*;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1")
public class AwardWorkspaceController {
    private final InjuryScenarioService scenarios;
    private final AwardWorkspaceService workspace;
    public AwardWorkspaceController(InjuryScenarioService scenarios,AwardWorkspaceService workspace) {
        this.scenarios=scenarios; this.workspace=workspace;
    }
    @GetMapping("/cases/{caseId}/compensation/context") @PreAuthorize("hasAuthority('COMPENSATION_READ')")
    public AwardWorkspaceService.Context context(@PathVariable Long caseId) { return workspace.context(caseId); }
    @PostMapping("/cases/{caseId}/compensation/scenarios") @PreAuthorize("hasAuthority('COMPENSATION_CALCULATE')")
    public CompensationResponse scenario(@PathVariable Long caseId,@Valid @RequestBody InjuryScenarioRequest request) {
        return CompensationResponse.from(scenarios.save(caseId,request));
    }
    @GetMapping("/awards/{awardId}/finance") @PreAuthorize("hasAuthority('AWARD_READ')")
    public AwardWorkspaceService.Finance finance(@PathVariable Long awardId) { return workspace.finance(awardId); }
}
