package com.travelplanner.plan;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;

import java.math.BigDecimal;
import java.time.LocalTime;

@TableName("itinerary_item")
public class PlanItemEntity {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long planId;
    private Integer dayIndex;
    private Integer sortOrder;
    private Long poiId;
    private LocalTime startTime;
    private LocalTime endTime;
    private Integer transitMin;
    private BigDecimal transitKm;
    private BigDecimal transitCost;
    private BigDecimal itemCost;
    private String note;

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public Long getPlanId() {
        return planId;
    }

    public void setPlanId(Long planId) {
        this.planId = planId;
    }

    public Integer getDayIndex() {
        return dayIndex;
    }

    public void setDayIndex(Integer dayIndex) {
        this.dayIndex = dayIndex;
    }

    public Integer getSortOrder() {
        return sortOrder;
    }

    public void setSortOrder(Integer sortOrder) {
        this.sortOrder = sortOrder;
    }

    public Long getPoiId() {
        return poiId;
    }

    public void setPoiId(Long poiId) {
        this.poiId = poiId;
    }

    public LocalTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalTime startTime) {
        this.startTime = startTime;
    }

    public LocalTime getEndTime() {
        return endTime;
    }

    public void setEndTime(LocalTime endTime) {
        this.endTime = endTime;
    }

    public Integer getTransitMin() {
        return transitMin;
    }

    public void setTransitMin(Integer transitMin) {
        this.transitMin = transitMin;
    }

    public BigDecimal getTransitKm() {
        return transitKm;
    }

    public void setTransitKm(BigDecimal transitKm) {
        this.transitKm = transitKm;
    }

    public BigDecimal getTransitCost() {
        return transitCost;
    }

    public void setTransitCost(BigDecimal transitCost) {
        this.transitCost = transitCost;
    }

    public BigDecimal getItemCost() {
        return itemCost;
    }

    public void setItemCost(BigDecimal itemCost) {
        this.itemCost = itemCost;
    }

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}
