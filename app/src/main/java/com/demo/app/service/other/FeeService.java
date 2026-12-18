package com.demo.app.service.other;

import com.alibaba.fastjson.JSONObject;
import com.demo.app.mapper.other.FeeMapper;
import com.demo.app.service.Auth;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import enums.ErrorCodeEnum;
import enums.MenuEnum;
import io.swagger.models.auth.In;
import model.dto.del.BatchDeleteDto;
import model.dto.other.*;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestBody;
import result.CommonConstants;
import result.Result;
import util.SearchFilter;
import util.StringUtils;
import util.date.DateUtils;

import javax.mail.*;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeMessage;
import javax.net.ssl.SSLSocketFactory;
import java.sql.Timestamp;
import java.util.*;

@Service
public class FeeService {

    @Autowired
    FeeMapper feeMapper;

    public Result updateFeeStatus(UpdateFeeStatusDto updateFeeStatusDto) {
        if(updateFeeStatusDto.getUserId() == null){
            return Result.failure(ErrorCodeEnum.SYS_ERR_VALIDATION_MISSING_PARAMS.setParam("userId"));
        }

        if(updateFeeStatusDto.getId() == null){
            return Result.failure(ErrorCodeEnum.SYS_ERR_VALIDATION_MISSING_PARAMS.setParam("id"));
        }

        if(updateFeeStatusDto.getStatus() == null){
            return Result.failure(ErrorCodeEnum.SYS_ERR_VALIDATION_MISSING_PARAMS.setParam("status"));
        }

        if (feeMapper.updateFeeStatus(
                updateFeeStatusDto.getId(),
                updateFeeStatusDto.getStatus(),
                updateFeeStatusDto.getUserId(),
                updateFeeStatusDto.getMemo()) > 0) {
            return Result.success();
        } else {
            return Result.failure(ErrorCodeEnum.SYS_ERR_UPDATE_FAILED);
        }
    }
    public Result getFee(SearchFeeReportDto searchFeeReportDto) {
        if(Objects.equals(searchFeeReportDto.getUserId(), 0)){
            searchFeeReportDto.setUserId(null);
        }
        List<FeeReportEntity> feeList = feeMapper.getFee(searchFeeReportDto);

        for (FeeReportEntity fee : feeList) {
            List<FeeDetailReportEntity> feeDetailList = feeMapper.getFeeDetail(fee.getId());
            fee.setFeeDetailReport(feeDetailList);
        }

        return Result.success(feeList);
    }

    public Result getCoachFee(SearchFeeReportDto searchFeeReportDto) {
        if(searchFeeReportDto.getType() == null){
            return Result.failure(ErrorCodeEnum.SYS_ERR_VALIDATION_MISSING_PARAMS.setParam("type"));
        }

        List<FeeReportEntity> feeList = feeMapper.getFee(searchFeeReportDto);

        for (FeeReportEntity fee : feeList) {
            List<FeeDetailReportEntity> feeDetailList = feeMapper.getFeeDetail(fee.getId());
            fee.setFeeDetailReport(feeDetailList);
        }

        return Result.success(feeList);
    }

    public Result getTuitionFee(SearchFeeReportDto searchFeeReportDto) {
        if(searchFeeReportDto.getType() == null){
            return Result.failure(ErrorCodeEnum.SYS_ERR_VALIDATION_MISSING_PARAMS.setParam("type"));
        }

        List<FeeReportEntity> feeList = feeMapper.getFee(searchFeeReportDto);

        for (FeeReportEntity fee : feeList) {
            List<FeeDetailReportEntity> feeDetailList = feeMapper.getFeeDetail(fee.getId());
            fee.setFeeDetailReport(feeDetailList);
        }

        return Result.success(feeList);
    }

    public Result sendFeeMail(@RequestBody FeeMailRequest feeMailRequest){
        // 期別與帳單 id 至少要有一個，否則會對所有帳單寄信
        if (StringUtils.isEmpty(feeMailRequest.getPeriod()) && feeMailRequest.getFeeId() == null) {
            return Result.failure(ErrorCodeEnum.SYS_ERR_VALIDATION_MISSING_PARAMS.setParam("period"));
        }

        String pwd = "euezgnczlagymohe";
        String mailFrom = "ilsjc0721@gmail.com";
        // Get mailFrom
        MailSettingEntity mailSetting = feeMapper.getMailSetting();
        if (mailSetting != null){
            mailFrom = mailSetting.getMailFrom();
            pwd = mailSetting.getPwd();
        }
        // 逐封處理：一封失敗不影響其他封，最後回報沒寄出的名單
        int sentCount = 0;
        List<String> failedList = new ArrayList<>();
        {
            SearchFeeReportDto searchFee = new SearchFeeReportDto();
            if (feeMailRequest.getPeriod() != null)
                searchFee.setPeriod(feeMailRequest.getPeriod());
            if (feeMailRequest.getFeeId() != null)
                searchFee.setFeeId(feeMailRequest.getFeeId());
            List<FeeReportEntity> feeList = feeMapper.getFee(searchFee);
            for (FeeReportEntity fee : feeList) {
                if (StringUtils.isEmpty(fee.getEmail())){
                    failedList.add(fee.getUserName() + "(未設定Email)");
                    continue;
                }
                try {
                List<FeeDetailReportEntity> feeDetailList = feeMapper.getFeeDetail(fee.getId());
                StringBuilder str = new StringBuilder();
                str.append("Fee period:" + fee.getPeriod() + "<br/>");
                str.append("Type:" + fee.getType() + "<br/>");
                str.append("Total hours:" + (fee.getHours() == null ? "0" : fee.getHours().toString()) + "<br/>");
                str.append("Total fee:" + (fee.getAmount() == null ? "0" : fee.getAmount().toString()) + "<br/>");
                str.append("Status:" + fee.getStatus() + "<br/>");
                str.append("Memo:" + fee.getMemo() + "<br/>");
                str.append("<table border=\"1\" cellpadding=\"1\" cellspacing=\"1\"> <tbody>");
                str.append("<tr>");
                str.append("<td>Class Date</td>");
                str.append("<td>Class Name</td>");
                str.append("<td>Hours</td>");
                str.append("<td>Fee</td>");
                str.append("<td>Coach</td>");
                str.append("<td>Student</td>");
                str.append("</tr>");
                for (FeeDetailReportEntity feeDetail : feeDetailList){
                    str.append("<tr>");
                    str.append("<td>" + DateUtils.parseDateToStr("yyyy-MM-dd", feeDetail.getClassDate()) +"</td>");
                    str.append("<td>" + feeDetail.getClassName() +"</td>");
                    str.append("<td>" + feeDetail.getClassHours() +"</td>");
                    str.append("<td>" + feeDetail.getClassFee() +"</td>");
                    str.append("<td>" + feeDetail.getClassCoachName() +"</td>");
                    str.append("<td>" + feeDetail.getClassStudentName() +"</td>");
                    str.append("</tr>");
                }
                str.append("</tbody> </table>");
                if (sendMail(mailFrom, pwd, fee.getEmail(), feeMailRequest.getSubject(), str.toString())) {
                    sentCount++;
                } else {
                    failedList.add(fee.getUserName());
                }
                } catch (Exception e) {
                    e.printStackTrace();
                    failedList.add(fee.getUserName());
                }
//                sendMail(mailFrom, pwd, "kyle.summer@gmail.com", feeMailRequest.getSubject(), str.toString());
            }
        }
        if (!failedList.isEmpty()) {
            return Result.failure(ErrorCodeEnum.FEE_ERR_MAIL_FAILED.getCode(),
                    ErrorCodeEnum.FEE_ERR_MAIL_FAILED.getMsg() + "：" + String.join("、", failedList) + "（已成功寄出 " + sentCount + " 封）");
        }
        return Result.success();
    }

    /** 寄出回傳 true；SMTP 失敗回傳 false（不再被當成成功） */
    private boolean sendMail(String mailFrom, String pwd, String mailTo, String subject, String content){
        Properties properties = new Properties();
        properties.setProperty("mail.transport.protocol", "smtp");
        properties.setProperty("mail.host", "smtp.gmail.com");
        properties.setProperty("mail.smtp.starttls.enable", "true");
        properties.setProperty("mail.smtp.ssl.trust", "smtp.gmail.com");
        properties.setProperty("mail.smtp.auth", "true");
        properties.setProperty("mail.smtp.port", "465");
        properties.setProperty("mail.smtp.user", mailFrom);
        properties.setProperty("mail.smtp.password", pwd);
        properties.setProperty("mail.smtp.socketFactory.class", "javax.net.ssl.SSLSocketFactory");
//        properties.put("mail.debug", "true");

        Auth auth = new Auth(mailFrom, pwd);
        Session session = Session.getDefaultInstance(properties, auth);

        try{
            MimeMessage message = new MimeMessage(session);
            message.setSender(new InternetAddress(mailFrom));
            message.setRecipient(Message.RecipientType.TO, new InternetAddress(mailTo));
            message.setSubject(subject);
            message.setContent(content, "text/html;charset=UTF-8");
            Transport transport = session.getTransport();
            transport.send(message);
            transport.close();
        }catch (MessagingException mex) {
            mex.printStackTrace();
            return false;
        }
        return true;
    }

    public Result getDeposit(SearchFilter searchFilter) {
        SearchDepositDto searchDepositDto = new SearchDepositDto();
        if (Objects.nonNull(searchFilter.getFilters())) {
            searchDepositDto = getSearchDepositDto(searchFilter.getFilters());
        }

        PageHelper.startPage(searchFilter.getPageNum(), searchFilter.getPageSize());
        List<DepositEntity> depositList = feeMapper.getDeposit(searchDepositDto);

        PageInfo<DepositEntity> selectDepositPageInfo = new PageInfo<>(depositList);
        return Result.success(selectDepositPageInfo);
    }

    private SearchDepositDto getSearchDepositDto(JSONObject jsonObject) {
        SearchDepositDto searchDepositDto = new SearchDepositDto();
        Timestamp startDate = jsonObject.getTimestamp("startDate");
        Timestamp endDate = jsonObject.getTimestamp("endDate");
        Integer userId = jsonObject.getInteger("userId");
        String type = jsonObject.getString("type");

        if (Objects.nonNull(startDate)) {
            searchDepositDto.setStartDate(startDate);
        }
        if (Objects.nonNull(endDate)) {
            searchDepositDto.setEndDate(endDate);
        }
        if (Objects.nonNull(userId)) {
            searchDepositDto.setUserId(userId);
        }
        if (Objects.nonNull(type)) {
            searchDepositDto.setType(type);
        }

        return searchDepositDto;
    }

    public Result getSummaryDeposit(Integer id) {
        Integer value = feeMapper.getSummaryDeposit(id);
        return Result.success(value);
    }

    /** 退費一律以負數儲存（不論使用者輸入正或負），新增與編輯共用；其他類型原樣保留。 */
    static Integer normalizeDepositSign(String type, Integer deposit) {
        if (deposit == null || !Objects.equals(type, "退費")) {
            return deposit;
        }
        return -Math.abs(deposit);
    }

    /** 到課確認自動產生的扣款列（帶 class_id）只能由取消到課確認還原，不可手動改刪。 */
    private static boolean isSystemDeposit(DepositEntity deposit) {
        return deposit.getClassId() != null && deposit.getClassId() != 0;
    }

    @Transactional(rollbackFor = Exception.class)
    public Result insertDeposit(DepositEntity insertDeposit) {
        DepositEntity deposit = new DepositEntity();
        BeanUtils.copyProperties(insertDeposit, deposit);
        deposit.setDeposit(normalizeDepositSign(deposit.getType(), deposit.getDeposit()));
        int res = feeMapper.insertDeposit(deposit);
        if (res == CommonConstants.DeleteCodeStatus.IS_NOT_DELETE) {
            return Result.failure(ErrorCodeEnum.SYS_ERR_CREATE_FAILED);
        } else {
            return Result.success();
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public Result updateDeposit(DepositEntity updateDeposit) {
        DepositEntity deposit = new DepositEntity();
        BeanUtils.copyProperties(updateDeposit, deposit);

        // 類型與是否為系統列以資料庫現有資料為準（編輯時前端不會送 type）
        DepositEntity existing = deposit.getId() == null ? null : feeMapper.getDepositById(deposit.getId());
        if (existing == null) {
            return Result.failure(ErrorCodeEnum.SYS_ERR_RECORD_NOT_FOUND);
        }
        if (isSystemDeposit(existing)) {
            return Result.failure(ErrorCodeEnum.DEPOSIT_ERR_SYSTEM_ROW);
        }
        deposit.setDeposit(normalizeDepositSign(existing.getType(), deposit.getDeposit()));

        int res = feeMapper.updateDeposit(deposit);

        if (res == CommonConstants.DeleteCodeStatus.IS_NOT_DELETE) {
            return Result.failure(ErrorCodeEnum.SYS_ERR_UPDATE_FAILED);
        } else {
            return Result.success();
        }
    }
    public Result delDeposit(DepositEntity delDeposit) {
        DepositEntity existing = delDeposit.getId() == null ? null : feeMapper.getDepositById(delDeposit.getId());
        if (existing != null && isSystemDeposit(existing)) {
            return Result.failure(ErrorCodeEnum.DEPOSIT_ERR_SYSTEM_ROW);
        }
        feeMapper.delDeposit(delDeposit.getId());
        return Result.success();
    }

    public Result getRevenue(SearchFeeReportDto searchFeeReportDto) {
        if(Objects.equals(searchFeeReportDto.getUserId(), 0)){
            searchFeeReportDto.setUserId(null);
        }
        List<RevenueEntity> revenueList = feeMapper.getRevenue(searchFeeReportDto);

        return Result.success(revenueList);
    }

    public Result getClassroomFee(SearchClassroomFeeDto searchClassroomFeeDto) {
        List<ClassroomFeeEntity> list = feeMapper.getClassroomFee(searchClassroomFeeDto);

        return Result.success(list);
    }
}
