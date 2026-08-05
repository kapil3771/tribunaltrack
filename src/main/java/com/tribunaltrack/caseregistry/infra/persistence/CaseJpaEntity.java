package com.tribunaltrack.caseregistry.infra.persistence;

import com.tribunaltrack.shared.persistence.BaseEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.time.LocalTime;

/**
 * JPA row mapping for the {@code cases} table (Blueprint §4; unique fir_no +
 * police_station natural key). Persistence adapter type for the framework-free
 * {@link com.tribunaltrack.caseregistry.domain.model.Case} aggregate.
 */
@Entity
@Table(name = "cases")
public class CaseJpaEntity extends BaseEntity {

    @Column(name = "fir_number", nullable = false, length = 100)
    private String firNumber;

    @Column(name = "fir_date")
    private LocalDate firDate;

    @Column(name = "police_station", nullable = false, length = 100)
    private String policeStation;

    @Column(name = "section", length = 100)
    private String section;

    @Column(name = "accident_date", nullable = false)
    private LocalDate accidentDate;

    @Column(name = "accident_time")
    private LocalTime accidentTime;

    @Column(name = "accident_place", length = 255)
    private String accidentPlace;

    @Column(name = "nature_of_accident", length = 30)
    private String natureOfAccident;

    @Column(name = "current_status", nullable = false, length = 30)
    private String currentStatus;

    public CaseJpaEntity() {
        // JPA + persistence mapper (populated via setters)
    }

    public String getFirNumber() {
        return firNumber;
    }

    public void setFirNumber(String firNumber) {
        this.firNumber = firNumber;
    }

    public LocalDate getFirDate() {
        return firDate;
    }

    public void setFirDate(LocalDate firDate) {
        this.firDate = firDate;
    }

    public String getPoliceStation() {
        return policeStation;
    }

    public void setPoliceStation(String policeStation) {
        this.policeStation = policeStation;
    }

    public String getSection() {
        return section;
    }

    public void setSection(String section) {
        this.section = section;
    }

    public LocalDate getAccidentDate() {
        return accidentDate;
    }

    public void setAccidentDate(LocalDate accidentDate) {
        this.accidentDate = accidentDate;
    }

    public LocalTime getAccidentTime() {
        return accidentTime;
    }

    public void setAccidentTime(LocalTime accidentTime) {
        this.accidentTime = accidentTime;
    }

    public String getAccidentPlace() {
        return accidentPlace;
    }

    public void setAccidentPlace(String accidentPlace) {
        this.accidentPlace = accidentPlace;
    }

    public String getNatureOfAccident() {
        return natureOfAccident;
    }

    public void setNatureOfAccident(String natureOfAccident) {
        this.natureOfAccident = natureOfAccident;
    }

    public String getCurrentStatus() {
        return currentStatus;
    }

    public void setCurrentStatus(String currentStatus) {
        this.currentStatus = currentStatus;
    }
}
