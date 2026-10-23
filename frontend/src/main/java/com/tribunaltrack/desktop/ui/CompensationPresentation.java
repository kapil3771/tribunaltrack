package com.tribunaltrack.desktop.ui;

import com.tribunaltrack.desktop.api.compensation.CompensationApi.*;
import java.math.BigDecimal;
import java.util.*;

/** Presentation arithmetic compares saved server amounts; it never computes legal heads. */
public final class CompensationPresentation {
    public record Comparison(String head,BigDecimal first,BigDecimal second,BigDecimal difference,String firstBasis,String secondBasis) {}
    private CompensationPresentation(){}
    public static String money(BigDecimal value){return value==null?"Not recorded":"INR "+value.setScale(2,java.math.RoundingMode.HALF_UP).toPlainString();}
    public static String label(String name){return name==null?"Not recorded":name.toLowerCase(Locale.ROOT).replace('_',' ');}
    public static List<Comparison> compare(Computation first,Computation second){
        if(first==null||second==null)return List.of();
        if(!Objects.equals(first.caseId(),second.caseId())||!Objects.equals(first.victimPersonId(),second.victimPersonId()))
            throw new IllegalArgumentException("Compare scenarios for the same case and claimant");
        Set<String> heads=new TreeSet<>(first.items().keySet());heads.addAll(second.items().keySet());
        List<Comparison> lines=new ArrayList<>();
        for(String head:heads){BigDecimal a=first.items().getOrDefault(head,BigDecimal.ZERO),b=second.items().getOrDefault(head,BigDecimal.ZERO);
            lines.add(new Comparison(label(head),a,b,b.subtract(a),basis(first,head),basis(second,head)));}
        lines.add(new Comparison("PRINCIPAL TOTAL",first.total(),second.total(),second.total().subtract(first.total()),"saved server total","saved server total"));
        return lines;
    }
    public static String basis(Computation c,String head){
        if(c.scenario()==null)return "Legacy: basis not recorded";
        return c.scenario().inputs().stream().filter(i->i.head().equals(head)).map(i->label(i.basis())+" — "+i.explanation()
                +(i.documentId()==null?"":" · document #"+i.documentId()+" v"+i.versionNumber()+" · SHA-256 "+i.contentHash())).findFirst().orElse("Not included");
    }
}
