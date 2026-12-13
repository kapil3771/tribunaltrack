package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.workbench.WorkbenchApi.*;
import java.time.*;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class WorkbenchPresentationTest {
    private WorkItem item(LocalDate due,String state) { return new WorkItem("1:XI","Policy responses",1L,"R3/1","Complete Form XI",state,"Await recorded DAR review",due,new Link(1L,"FORMS",null,"XI",null,15L)); }
    @Test void workFiltersCombineQueueAvailabilityAndSearch() {
        var row=item(null,"BLOCKED");
        assertTrue(WorkbenchPresentation.matches(row,"Policy responses","Blocked","DAR",LocalDate.of(2026,10,24)));
        assertFalse(WorkbenchPresentation.matches(row,"SLSA","Blocked","DAR",LocalDate.of(2026,10,24)));
        assertFalse(WorkbenchPresentation.matches(row,"Policy responses","Available","DAR",LocalDate.of(2026,10,24)));
    }
    @Test void overdueRequiresAnActuallyRecordedPastDate() {
        var today=LocalDate.of(2026,10,24);
        assertFalse(WorkbenchPresentation.matches(item(null,"BLOCKED"),"All work","Overdue","",today));
        assertFalse(WorkbenchPresentation.matches(item(today,"BLOCKED"),"All work","Overdue","",today));
        assertTrue(WorkbenchPresentation.matches(item(today.minusDays(1),"BLOCKED"),"All work","Overdue","",today));
    }
    @Test void metricDrilldownUsesItsExactAuthorizedKeys() {
        var link=new Link(1L,"DOCUMENTS",3L,null,1,null);
        var first=new RecordRow("DOCUMENT:3:1","DOCUMENT_VERSION","Source v1","AVAILABLE","hash1",null,"UNKNOWN",link);
        var second=new RecordRow("DOCUMENT:3:2","DOCUMENT_VERSION","Source v2","AVAILABLE","hash2",null,"UNKNOWN",new Link(1L,"DOCUMENTS",3L,null,2,null));
        var tower=new Tower(null,"io","IO",null,null,null,List.of(),List.of(),List.of(new Section("DOCUMENTS","Document versions",null,List.of(first,second))),
                List.of(),List.of(),List.of(),Instant.now(),List.of());
        assertEquals(List.of(first),WorkbenchPresentation.recordsFor(tower,new Metric("Pinned original",List.of("DOCUMENT:3:1"))));
    }
    @Test void timelineRetainsDateOnlyPrecisionAndUnknownValues() {
        var event=new TimelineEvent("HELD:1","Held",null,LocalDate.of(2026,10,23),"UNKNOWN","Recorded outcome",null);
        assertEquals("2026-10-23 · date only",WorkbenchPresentation.date(event));assertEquals("UNKNOWN",WorkbenchPresentation.label(null));
    }
    @Test void drilldownsMapToExistingCaseSections() {
        assertEquals("Forms",WorkbenchPresentation.targetTab(new Link(1L,"FORMS",9L,"VII",null,null)));
        assertEquals("Documents",WorkbenchPresentation.targetTab(new Link(1L,"DOCUMENTS",7L,null,2,null)));
        assertEquals("Tribunal proceedings",WorkbenchPresentation.targetTab(new Link(1L,"NOTICES",7L,null,null,null)));
        assertEquals("Compensation & Awards",WorkbenchPresentation.targetTab(new Link(1L,"REPORTS",4L,null,null,null)));
    }
    @Test void historicalCopyUsesGlobalRecipientDestinationWithoutClaimingCaseAccess() {
        CaseNavigation nav=new CaseNavigation(){public void openCase(long id){assertEquals(8,id);}public void backToCaseRegistry(){}};
        nav.openLink(new Link(8L,"TOWER",null,null,null,null));
    }
}
