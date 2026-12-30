package com.doneysflow.app;

public class Enquiry {
    public long id;
    public String code = "";
    public String name = "";
    public String phone = "";
    public String model = "";
    public String city = "";
    public String source = "Walk-in";
    public String finance = "Finance";
    public String budget = "";
    public String followUpDate = "";
    public String nextFollowUpDate = "";
    public String status = "Warm";
    public String subStatus = "";
    public String currentActivity = "";
    public String prevModels = "";
    public String remark = "";
    public boolean testDrive = false;
    public boolean homeMeet = false;
    public boolean favorite = false;
    public boolean hasExchange = false;
    public String exchangeModel = "";
    public String exchangeYear = "";
    public String exchangeKm = "";
    public String exchangeValue = "";
    public String exchangeOwnership = "";
    public String exchangeRemark = "";
    public String allottedByKey = "";
    public String allottedByName = "";
    public String allottedAt = "";
    public String prevOwnerName = "";
    public String createdAt = "";

    public static class FollowUpLog {
        public long id;
        public long enquiryId;
        public String logDate = "";
        public String status = "";
        public String subStatus = "";
        public String currentActivity = "";
        public String remark = "";
        public long updatedAt = 0L;
    }
}
