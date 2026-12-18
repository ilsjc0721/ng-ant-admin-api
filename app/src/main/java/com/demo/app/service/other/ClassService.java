package com.demo.app.service.other;

import com.alibaba.fastjson.JSONObject;
import com.demo.app.mapper.other.ClassMapper;
import com.demo.app.mapper.other.CourseMapper;
import com.demo.app.mapper.other.FeeDetailMapper;
import com.demo.app.mapper.other.FeeMapper;
import com.demo.app.service.user.UserService;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import enums.ErrorCodeEnum;
import model.dto.del.BatchDeleteDto;
import model.dto.other.*;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.RequestBody;
import result.Result;
import util.SearchFilter;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.stream.Collectors;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

@Service
public class ClassService {
    @Autowired
    ClassMapper classMapper;

    @Autowired
    CourseMapper courseMapper;

    @Autowired
    FeeMapper feeMapper;

    @Autowired
    UserService userService;

    @Autowired
    FeeDetailMapper feeDetailMapper;
    public Result list(SearchFilter searchFilter) {
        SearchClassDto searchClassDto = new SearchClassDto();
        if (Objects.nonNull(searchFilter.getFilters())) {
            searchClassDto = getSearchClassDto(searchFilter.getFilters());
        }

        PageHelper.startPage(searchFilter.getPageNum(), searchFilter.getPageSize());
        List<ClassResponse> classResponseList = classMapper.selectClass(searchClassDto);
        for (ClassResponse classResponse : classResponseList) {
             String ClassStatus = classMapper.getClassStatusById(classResponse.getId());
            if (ClassStatus.equals("") || ClassStatus.equals("new")){
                if (Boolean.TRUE.equals(classResponse.getCourseChecked())){
                    classResponse.setClassStatus("confirm");
                }
            } else{
                classResponse.setClassStatus("paid");
            }
            //
            classResponse.setCoachId(new ArrayList<>());
            classResponse.setStudentId(new ArrayList<>());
            List<ClassCoachResponse> classCoachResponseList = classMapper.selectClassCoach(classResponse.getId());
            for (ClassCoachResponse classCoachResponse : classCoachResponseList){
                if (!classCoachResponse.getName().equals("")){
                    if (classResponse.getCoach() != null){
                        classResponse.setCoach(classResponse.getCoach() + "," + classCoachResponse.getName());
                    } else {
                        classResponse.setCoach(classCoachResponse.getName());
                    }
                    classResponse.getCoachId().add(classCoachResponse.getId());
                }
            }
            List<ClassStudentResponse> classStudentResponseList = classMapper.selectClassStudent(classResponse.getId());
            for (ClassStudentResponse classStudentResponse : classStudentResponseList){
                if (!classStudentResponse.getName().equals("")){
                    if (classResponse.getStudent() != null){
                        classResponse.setStudent(classResponse.getStudent() + "," + classStudentResponse.getName());
                    } else {
                        classResponse.setStudent(classStudentResponse.getName());
                    }
                    classResponse.getStudentId().add(classStudentResponse.getId());
                }
                if (!classStudentResponse.getParentName().equals("")){
                    if (classResponse.getParent() != null){
                        classResponse.setParent(classResponse.getParent() + "," + classStudentResponse.getParentName());
                    } else {
                        classResponse.setParent(classStudentResponse.getParentName());
                    }
//                    classResponse.getStudentId().add(classStudentResponse.getId());
                }
            }
        }

        PageInfo<ClassResponse> selectClaseePageInfo = new PageInfo<>(classResponseList);
        return Result.success(selectClaseePageInfo);
    }

    public Result listClassStudent(SearchFilter searchFilter){
        String name = "";
        if (Objects.nonNull(searchFilter.getFilters())) {
            JSONObject filters = searchFilter.getFilters();
            name = filters.getString("name");
        }

        PageHelper.startPage(searchFilter.getPageNum(), searchFilter.getPageSize());
        List<ClassStudentResponse> classStudentResponseList = classMapper.listClassStudent(name);
        PageInfo<ClassStudentResponse> selectClassStudentPageInfo = new PageInfo<>(classStudentResponseList);
        return Result.success(selectClassStudentPageInfo);
    }

    /**
     * 排課寫入前的檢查：必填清單、教練與學員去重、課程人數上限。
     * 通過回傳 null；不通過回傳要給前端的錯誤（此時尚未寫入任何資料）。
     */
    private Result checkClassRequest(ClassRequest classRequest, List<CourseEntity> courseEntityList) {
        if (courseEntityList.isEmpty()) {
            return Result.failure(ErrorCodeEnum.SYS_ERR_RECORD_NOT_FOUND);
        }
        if (classRequest.getCoachId() == null) {
            return Result.failure(ErrorCodeEnum.SYS_ERR_VALIDATION_MISSING_PARAMS.setParam("coachId"));
        }
        if (classRequest.getChildId() == null) {
            return Result.failure(ErrorCodeEnum.SYS_ERR_VALIDATION_MISSING_PARAMS.setParam("childId"));
        }
        if (classRequest.getAdjustAmountList() == null) {
            classRequest.setAdjustAmountList(new ArrayList<>());
        }
        // 同一教練或學員重複出現只算一次，避免重複收費
        classRequest.setCoachId(classRequest.getCoachId().stream().filter(Objects::nonNull).distinct().collect(Collectors.toList()));
        classRequest.setChildId(classRequest.getChildId().stream().filter(Objects::nonNull).distinct().collect(Collectors.toList()));
        Integer limit = courseEntityList.get(0).getLimit();
        // 上限未設定或為 0 視為不限（與前端一致：未設定時前端允許 99 人）
        if (limit != null && limit > 0 && classRequest.getChildId().size() > limit) {
            return Result.failure(ErrorCodeEnum.CLASS_ERR_OVER_LIMIT);
        }
        return null;
    }

    @Transactional(rollbackFor = Exception.class)
    public Result insertClass(@RequestBody @Validated ClassRequest classRequest){
//        if (isUniqueUserName(insertUserDto.getUserName())) {
//            return Result.failure(ErrorCodeEnum.SYS_ERR_ACCOUNT);
//        }
//        Integer tuitionFee = 0;
        SearchCourseDto searchCourseDto = new SearchCourseDto();
        searchCourseDto.setId(classRequest.getCourseId());
        List<CourseEntity> courseEntityList = courseMapper.selectCourse(searchCourseDto);
        Result checkResult = checkClassRequest(classRequest, courseEntityList);
        if (checkResult != null) {
            return checkResult;
        }
        if (classRequest.getClassDateList() == null) {
            return Result.failure(ErrorCodeEnum.SYS_ERR_VALIDATION_MISSING_PARAMS.setParam("classDateList"));
        }
        Optional<CourseEntity> courseEntity = courseEntityList.stream().findFirst();
        List<CourseFeeEntity> courseFeeList = courseMapper.selectCourseFee(classRequest.getCourseId());
        List<ClassStudentEntity>  classStudentList = new ArrayList<>();
        List<ClassCoachEntity>  classCoachList = new ArrayList<>();
        for (ClassDateEntity classDateEntity : classRequest.getClassDateList()){
            ClassEntity classEntity = new ClassEntity();
            classEntity.setLocation(classRequest.getLocation());
            classEntity.setCourseId(classRequest.getCourseId());
            classEntity.setCourseId(classRequest.getCourseId());
            classEntity.setHours(classRequest.getHours());
            classEntity.setUpdateUser(classRequest.getUpdateUser());
            classEntity.setStartDatetime(classDateEntity.getStartDatetime());
            classEntity.setEndDatetime(classDateEntity.getEndDatetime());
            classEntity.setClassroomFee(classRequest.getClassroomFee());
            classEntity.setCourseType(courseEntityList.get(0).getCourseType());
            int res = classMapper.insert(classEntity);
            // Coach
            for (Integer coachId : classRequest.getCoachId()){
                ClassCoachEntity classCoach = new ClassCoachEntity();
                classCoach.setClassId(classEntity.getId());
                classCoach.setCoachId(coachId);
                Optional<CourseFeeEntity> courseFeeEntity = courseFeeList.stream().filter(e -> Objects.equals(e.getCoachId(), coachId)).findFirst();
                Optional<AdjustAmountEntity> adjustAmountEntity = classRequest.getAdjustAmountList().stream().filter(e -> Objects.equals(e.getCoachID(), coachId)).findFirst();
                if (courseFeeEntity.isPresent()){
                    classCoach.setCoachType(courseFeeEntity.get().getCoachType());
                }
                if(adjustAmountEntity.isPresent()){
                    classCoach.setCoachFee(adjustAmountEntity.get().getCoachFee());
                    classCoach.setCoachTotal(adjustAmountEntity.get().getAdjustAmount());
                }
                classCoachList.add(classCoach);
            }
            // Student
            for (Integer childId : classRequest.getChildId()){
                ClassStudentEntity classStudent = new ClassStudentEntity();
                classStudent.setClassId(classEntity.getId());
                classStudent.setStudentId(childId);
                Optional<AdjustAmountEntity> adjustAmountEntity = classRequest.getAdjustAmountList().stream().filter(e -> Objects.equals(e.getStudentId(), childId)).findFirst();
                if(adjustAmountEntity.isPresent()){
                    classStudent.setTuitionFee(adjustAmountEntity.get().getTuitionFee());
                    classStudent.setTuitionTotal(adjustAmountEntity.get().getAdjustAmount());
                }
                classStudentList.add(classStudent);
            }
        }
        if (classCoachList.size() > 0){
            classMapper.insertClassCoachByList(classCoachList);
        }
        if (classStudentList.size() > 0){
            classMapper.insertClassStudentByList(classStudentList);
        }
//        if (res == CommonConstants.DeleteCodeStatus.IS_NOT_DELETE) {
//            return Result.failure(ErrorCodeEnum.SYS_ERR_CREATE_FAILED);
//        }
        return Result.success();
    }

    @Transactional(rollbackFor = Exception.class)
    public Result updateClass(@RequestBody @Validated ClassRequest classRequest){
//        if (isUniqueUserName(insertUserDto.getUserName())) {
//            return Result.failure(ErrorCodeEnum.SYS_ERR_ACCOUNT);
//        }

        String errMsg = "";
        Integer id = classRequest.getId();
        if (id == null) {
            return Result.failure(ErrorCodeEnum.SYS_ERR_VALIDATION_MISSING_PARAMS.setParam("id"));
        }
        // 先鎖住這堂課，避免修改名單與到課確認同時進行
        classMapper.lockClass(id);
        Integer checkedCount = classMapper.getCheckedCount(id);
        if (checkedCount > 0){
            // errMsg = "課程已做到課確認, 不可修改!";
            return Result.failure(ErrorCodeEnum.CLASS_ERR_CHECKED_CANNOT_UPDATE);
        }

        // 所有檢查都在刪除教練與學員名單之前完成
        SearchCourseDto searchCourseDto = new SearchCourseDto();
        searchCourseDto.setId(classRequest.getCourseId());
        List<CourseEntity> courseEntityList = courseMapper.selectCourse(searchCourseDto);
        Result checkResult = checkClassRequest(classRequest, courseEntityList);
        if (checkResult != null) {
            return checkResult;
        }

        classMapper.updateClassById(classRequest);
        classMapper.deleteClassCoach(classRequest.getId());
        classMapper.deleteClassStudent(classRequest.getId());

        Optional<CourseEntity> courseEntity = courseEntityList.stream().findFirst();
        List<CourseFeeEntity> courseFeeList = courseMapper.selectCourseFee(classRequest.getCourseId());
        
        List<ClassStudentEntity>  classStudentList = new ArrayList<>();
        List<ClassCoachEntity>  classCoachList = new ArrayList<>();
        // Coach
        for (Integer coachId : classRequest.getCoachId()){
            ClassCoachEntity classCoach = new ClassCoachEntity();
            classCoach.setCoachId(coachId);
            classCoach.setClassId(classRequest.getId());
            Optional<CourseFeeEntity> courseFeeEntity = courseFeeList.stream().filter(e -> Objects.equals(e.getCoachId(), coachId)).findFirst();
            Optional<AdjustAmountEntity> adjustAmountEntity = classRequest.getAdjustAmountList().stream().filter(e -> Objects.equals(e.getCoachID(), coachId)).findFirst();
            if (courseFeeEntity.isPresent()){
                classCoach.setCoachType(courseFeeEntity.get().getCoachType());
            }
            if(adjustAmountEntity.isPresent()){
                classCoach.setCoachFee(adjustAmountEntity.get().getCoachFee());
                classCoach.setCoachTotal(adjustAmountEntity.get().getAdjustAmount());
            }
            classCoachList.add(classCoach);
        }
        // Student
        for (Integer childId : classRequest.getChildId()){
            ClassStudentEntity classStudent = new ClassStudentEntity();
            classStudent.setClassId(classRequest.getId());
            classStudent.setStudentId(childId);
            Optional<AdjustAmountEntity> adjustAmountEntity = classRequest.getAdjustAmountList().stream().filter(e -> Objects.equals(e.getStudentId(), childId)).findFirst();
            if(adjustAmountEntity.isPresent()){
                classStudent.setTuitionFee(adjustAmountEntity.get().getTuitionFee());
                classStudent.setTuitionTotal(adjustAmountEntity.get().getAdjustAmount());
            }
            classStudentList.add(classStudent);
        }
        if (classCoachList.size() > 0){
            classMapper.insertClassCoachByList(classCoachList);
        }
        if (classStudentList.size() > 0){
            classMapper.insertClassStudentByList(classStudentList);
        }
        return Result.success();
    }

    @Transactional(rollbackFor = Exception.class)
    public Result delClass(BatchDeleteDto batchDeleteDto) {
        String errMsg = "";
        for (Integer id : batchDeleteDto.getIds()){
            Integer feeCount = feeMapper.getFeeCount(id);
            if (feeCount > 0){
                errMsg = "課程尚有費用, 不可刪除!";
            }
        }
        if (errMsg.equals("")){
            classMapper.deleteBatchIds(batchDeleteDto.getIds());
            for (Integer id : batchDeleteDto.getIds()){
                classMapper.deleteClassCoach(id);
                classMapper.deleteClassStudent(id);
            }
            return Result.success();
        }
        return Result.failure(ErrorCodeEnum.FEE_ERR_CLASS_CANNOT_DELETE);
    }

    public Result getClassStudentDetail(Integer id) {
        List<ClassStudentResponse> classStudentResponseList = classMapper.selectClassStudent(id);
        return Result.success(classStudentResponseList);
    }

    public Result getClassFee(Integer id) {
        List<ClassFeeResponse> classFeeResponseList = classMapper.getClassFee(id);
        return Result.success(classFeeResponseList);
    }

    public Result getClassCalendar(Integer id, String classMonth, String classType) {
        List<ClassCalendar> classCalendar = new ArrayList<>();

        switch(classType){
            case "all" :
                classCalendar = classMapper.getClassCalendar_All(classMonth);
                break;
            case "coach" :
                classCalendar = classMapper.getClassCalendar_Coach(id, classMonth);
                break;
            case "student" :
                classCalendar = classMapper.getClassCalendar_Student(id, classMonth);
                break;
        }
        ClassCalendarResponse classCalendarResponse= new ClassCalendarResponse();

        classCalendarResponse.setOne(classCalendar.stream().filter(p -> p.getDays().equals(1)).collect(Collectors.toList()));
        classCalendarResponse.setTwo(classCalendar.stream().filter(p -> p.getDays().equals(2)).collect(Collectors.toList()));
        classCalendarResponse.setThree(classCalendar.stream().filter(p -> p.getDays().equals(3)).collect(Collectors.toList()));
        classCalendarResponse.setFour(classCalendar.stream().filter(p -> p.getDays().equals(4)).collect(Collectors.toList()));
        classCalendarResponse.setFive(classCalendar.stream().filter(p -> p.getDays().equals(5)).collect(Collectors.toList()));
        classCalendarResponse.setSix(classCalendar.stream().filter(p -> p.getDays().equals(6)).collect(Collectors.toList()));
        classCalendarResponse.setSeven(classCalendar.stream().filter(p -> p.getDays().equals(7)).collect(Collectors.toList()));
        classCalendarResponse.setEight(classCalendar.stream().filter(p -> p.getDays().equals(8)).collect(Collectors.toList()));
        classCalendarResponse.setNine(classCalendar.stream().filter(p -> p.getDays().equals(9)).collect(Collectors.toList()));
        classCalendarResponse.setTen(classCalendar.stream().filter(p -> p.getDays().equals(10)).collect(Collectors.toList()));
        classCalendarResponse.setEleven(classCalendar.stream().filter(p -> p.getDays().equals(11)).collect(Collectors.toList()));
        classCalendarResponse.setTwelve(classCalendar.stream().filter(p -> p.getDays().equals(12)).collect(Collectors.toList()));
        classCalendarResponse.setThirteen(classCalendar.stream().filter(p -> p.getDays().equals(13)).collect(Collectors.toList()));
        classCalendarResponse.setFourteen(classCalendar.stream().filter(p -> p.getDays().equals(14)).collect(Collectors.toList()));
        classCalendarResponse.setFifteen(classCalendar.stream().filter(p -> p.getDays().equals(15)).collect(Collectors.toList()));
        classCalendarResponse.setSixteen(classCalendar.stream().filter(p -> p.getDays().equals(16)).collect(Collectors.toList()));
        classCalendarResponse.setSeventeen(classCalendar.stream().filter(p -> p.getDays().equals(17)).collect(Collectors.toList()));
        classCalendarResponse.setEighteen(classCalendar.stream().filter(p -> p.getDays().equals(18)).collect(Collectors.toList()));
        classCalendarResponse.setNineteen(classCalendar.stream().filter(p -> p.getDays().equals(19)).collect(Collectors.toList()));
        classCalendarResponse.setTwenty(classCalendar.stream().filter(p -> p.getDays().equals(20)).collect(Collectors.toList()));
        classCalendarResponse.setTwentyOne(classCalendar.stream().filter(p -> p.getDays().equals(21)).collect(Collectors.toList()));
        classCalendarResponse.setTwentyTwo(classCalendar.stream().filter(p -> p.getDays().equals(22)).collect(Collectors.toList()));
        classCalendarResponse.setTwentyThree(classCalendar.stream().filter(p -> p.getDays().equals(23)).collect(Collectors.toList()));
        classCalendarResponse.setTwentyFour(classCalendar.stream().filter(p -> p.getDays().equals(24)).collect(Collectors.toList()));
        classCalendarResponse.setTwentyFive(classCalendar.stream().filter(p -> p.getDays().equals(25)).collect(Collectors.toList()));
        classCalendarResponse.setTwentySix(classCalendar.stream().filter(p -> p.getDays().equals(26)).collect(Collectors.toList()));
        classCalendarResponse.setTwentySeven(classCalendar.stream().filter(p -> p.getDays().equals(27)).collect(Collectors.toList()));
        classCalendarResponse.setTwentyEight(classCalendar.stream().filter(p -> p.getDays().equals(28)).collect(Collectors.toList()));
        classCalendarResponse.setTwentyNine(classCalendar.stream().filter(p -> p.getDays().equals(29)).collect(Collectors.toList()));
        classCalendarResponse.setThirty(classCalendar.stream().filter(p -> p.getDays().equals(30)).collect(Collectors.toList()));
        classCalendarResponse.setThirtyOne(classCalendar.stream().filter(p -> p.getDays().equals(31)).collect(Collectors.toList()));

        return Result.success(classCalendarResponse);
    }

    /**
     * 到課確認。整段在同一個交易內：任何一步失敗就全部還原。
     * 流程：先做只讀檢查（失敗直接回錯誤、不寫入）→ 以 course_checked 0→1 的更新當閘門擋重複確認 → 寫入費用。
     * 閘門之後不可再用 return Result.failure 中止（那樣不會還原），只能丟例外。
     */
    @Transactional(rollbackFor = Exception.class)
    public Result confirmClass(ClassConfirmRequest classConfirmRequest){
        Integer classId = classConfirmRequest.getId();
        if (classId == null) {
            return Result.failure(ErrorCodeEnum.SYS_ERR_VALIDATION_MISSING_PARAMS.setParam("id"));
        }
        if (classConfirmRequest.getClassDate() == null) {
            return Result.failure(ErrorCodeEnum.SYS_ERR_VALIDATION_MISSING_PARAMS.setParam("classDate"));
        }
        if (classConfirmRequest.getStudentList() == null) {
            return Result.failure(ErrorCodeEnum.SYS_ERR_VALIDATION_MISSING_PARAMS.setParam("studentList"));
        }

        // 學員、家長、金額一律以資料庫的排課資料為準，不採用前端送來的 studentId / tuitionFee
        Map<Integer, ClassStudentResponse> dbStudentByKeyId = new HashMap<>();
        for (ClassStudentResponse dbStudent : classMapper.selectClassStudent(classId)) {
            dbStudentByKeyId.put(dbStudent.getKeyId(), dbStudent);
        }
        Map<Integer, Integer> parentIdByKeyId = new HashMap<>();
        // 依 user id 排序後逐一鎖定，兩筆確認同時進行時不會互相等待
        TreeSet<Integer> feeUserIds = new TreeSet<>();
        for (ClassStudentRequest classStudent : classConfirmRequest.getStudentList()) {
            ClassStudentResponse dbStudent = dbStudentByKeyId.get(classStudent.getId());
            boolean charged = classStudent.getHours() != null && classStudent.getHours().compareTo(BigDecimal.ZERO) > 0;
            if (dbStudent == null
                    || classStudent.getHours() == null
                    || parentIdByKeyId.containsKey(classStudent.getId())
                    || (charged && dbStudent.getTuitionTotal() == null)) {
                return Result.failure(ErrorCodeEnum.CLASS_ERR_CONFIRM_DATA_MISMATCH);
            }
            Integer parentId = userService.getParentId(dbStudent.getId());
            if (parentId == null || parentId == 0) {
                return Result.failure(ErrorCodeEnum.CLASS_ERR_CONFIRM_DATA_MISMATCH);
            }
            parentIdByKeyId.put(classStudent.getId(), parentId);
            if (charged) {
                feeUserIds.add(parentId);
            }
        }
        List<ClassFeeResponse> classFeeResponseList = classMapper.getClassFee(classId);
        for (ClassFeeResponse ClassFee : classFeeResponseList) {
            if (ClassFee.getCoachId() > 0) {
                feeUserIds.add(ClassFee.getCoachId());
            }
        }
        // 這堂課若留有已出帳帳單的明細（舊版確認做到一半失敗的殘留），不可再確認，避免重複收費
        if (feeMapper.countNotNewFeeByClassId(classId) > 0) {
            return Result.failure(ErrorCodeEnum.FEE_ERR_NOT_NEW_CANNOT_ROLLBACK);
        }

        // 閘門：只有尚未確認的課會被更新成已確認；重複送出時影響 0 列，直接拒絕
        Integer gate = classMapper.markClassChecked(classId, classConfirmRequest.getUpdateUser());
        if (gate == null || gate != 1) {
            return Result.failure(ErrorCodeEnum.CLASS_ERR_ALREADY_CHECKED);
        }
        for (Integer feeUserId : feeUserIds) {
            feeMapper.lockUser(feeUserId);
        }
        // 未確認的課不應有任何費用；若有（舊版確認中途失敗的殘留）先清掉再重建，不會重複收費
        if (feeMapper.getFeeCount(classId) > 0) {
            clearClassFees(classId, classConfirmRequest.getUpdateUser());
        }

        DateFormat dateFormat = new  SimpleDateFormat("yyyyMM");
        dateFormat.setTimeZone(TimeZone.getTimeZone("Asia/Taipei"));
        Date date = new Date(classConfirmRequest.getClassDate().getTime());
        String ym = dateFormat.format(date);
        // Student
        for(ClassStudentRequest classStudent : classConfirmRequest.getStudentList()){
            classMapper.updateClassStudent(classStudent);
            // add feeDetail
            if (classStudent.getHours().compareTo(BigDecimal.ZERO) > 0){
                Integer parentId = parentIdByKeyId.get(classStudent.getId());
                Integer feeId = findOrCreateNewFee(parentId, ym, "tuition");
                FeeDetailEntity feeDetail = new FeeDetailEntity();
                feeDetail.setFeeId(feeId);
                feeDetail.setClassId(classId);
                feeDetail.setClassDate(classConfirmRequest.getClassDate());
                feeDetail.setClassHours(classStudent.getHours());
                int classFee = dbStudentByKeyId.get(classStudent.getId()).getTuitionTotal();
                feeDetail.setClassFee(classFee);
                feeDetail.setClassName(classConfirmRequest.getClassName());
                feeDetail.setClassLocation(classConfirmRequest.getLocation());
                feeDetailMapper.insertByEntity(feeDetail);
                LocalDate dateToCompare = LocalDate.of(2024, 10, 1);
                LocalDateTime dateTimeToCompare = dateToCompare.atStartOfDay();
                LocalDateTime timestampDateTime = classConfirmRequest.getClassDate().toLocalDateTime();
                DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");
                if (timestampDateTime.isAfter(dateTimeToCompare)) {
                    feeDetailMapper.insertDeposit(parentId, Timestamp.valueOf(LocalDateTime.now()), "扣款", -classFee, feeId, classId, "上課日期:" + timestampDateTime.format(formatter), Timestamp.valueOf(LocalDateTime.now()));
                }
                feeMapper.calculateFeeById(feeId, classConfirmRequest.getUpdateUser());
            }
        }
        // coach
        for(ClassFeeResponse ClassFee : classFeeResponseList){
            if (ClassFee.getCoachId() > 0){
                Integer feeId = findOrCreateNewFee(ClassFee.getCoachId(), ym, "coach");

                FeeDetailEntity newFeeDetail = new FeeDetailEntity();
                newFeeDetail.setFeeId(feeId);
                newFeeDetail.setClassId(classId);
                newFeeDetail.setClassDate(classConfirmRequest.getClassDate());
                newFeeDetail.setClassHours(ClassFee.getHours());
                newFeeDetail.setClassFee(ClassFee.getTotalAmount());
                newFeeDetail.setClassName(classConfirmRequest.getClassName());
                newFeeDetail.setClassLocation(classConfirmRequest.getLocation());
                feeDetailMapper.insertByEntity(newFeeDetail);
//                newFeeDetail.setClassCoachName(ClassFee.getName());
//                feeDetailMapper.insert(newFeeDetail);
                feeMapper.calculateFeeById(feeId, classConfirmRequest.getUpdateUser());
            }
        }
        feeMapper.insertClassroomFee(ym, classId);
        return Result.success();
    }

    /**
     * 找該使用者當期、同類型（tuition / coach）且仍為 new 的帳單，沒有就新增一張。
     * 已出帳（非 new）的帳單不再併入，事後金額不會變動。
     * 呼叫前已鎖定該使用者（lockUser），同一人的「查不到就新增」不會同時發生而拆成兩張。
     */
    private Integer findOrCreateNewFee(Integer userId, String period, String type) {
        Integer feeId = feeMapper.getNewFeeIdForUpdate(userId, period, type);
        if (feeId != null) {
            return feeId;
        }
        FeeEntity newFee = new FeeEntity();
        newFee.setPeriod(period);
        newFee.setUserID(userId);
        newFee.setType(type);
        newFee.setStatus("new");
        feeMapper.insert(newFee);
        return newFee.getId();
    }

    /**
     * 取消到課確認：確認時寫入的資料全部還原，course_checked 一律設回 0（不採用前端送來的值）。
     * 相關帳單只要有一張不是 new（已出帳）就拒絕。
     */
    @Transactional(rollbackFor = Exception.class)
    public Result rollbackConfirmClass(ClassConfirmRequest classConfirmRequest){
        Integer classId = classConfirmRequest.getId();
        if (classId == null) {
            return Result.failure(ErrorCodeEnum.SYS_ERR_VALIDATION_MISSING_PARAMS.setParam("id"));
        }
        // 先鎖住這堂課，與同時進行的到課確認排隊；以下檢查失敗時尚未寫入任何資料
        if (classMapper.lockClass(classId) == null) {
            return Result.failure(ErrorCodeEnum.SYS_ERR_RECORD_NOT_FOUND);
        }
        if (feeMapper.countNotNewFeeByClassId(classId) > 0) {
            return Result.failure(ErrorCodeEnum.FEE_ERR_NOT_NEW_CANNOT_ROLLBACK);
        }
        classMapper.unmarkClassChecked(classId, classConfirmRequest.getUpdateUser());
        clearClassFees(classId, classConfirmRequest.getUpdateUser());
        return Result.success();
    }

    /** 刪除這堂課產生的費用明細、扣款與場地費，並重算受影響的帳單。可重複執行。 */
    private void clearClassFees(Integer classId, Integer updateUser) {
        List<Integer> feeIdList = feeMapper.getFeeIdByClassId(classId);
        feeMapper.deleteFeeDetailByClassId(classId);
        for(Integer feeId : feeIdList){
            feeMapper.calculateFeeById(feeId, updateUser);
            // 明細刪光的 new 帳單一併刪除，不留下金額為 0 的空帳單
            feeMapper.deleteEmptyNewFee(feeId);
        }
        feeMapper.delClassroomFee(classId);
    }

    private SearchClassDto getSearchClassDto(JSONObject jsonObject) {
        SearchClassDto searchClassDto = new SearchClassDto();
        String name = jsonObject.getString("name");
        Timestamp startDate = jsonObject.getTimestamp("startDate");
        Timestamp endDate = jsonObject.getTimestamp("endDate");
        Integer coach = jsonObject.getInteger("coach");
        Integer student = jsonObject.getInteger("student");
        Boolean notConfirm = jsonObject.getBoolean("notConfirm");
        Boolean joinFee = jsonObject.getBoolean("joinFee");
        if (Objects.nonNull(name)) {
            searchClassDto.setName(name);
        }
        if (Objects.nonNull(startDate)) {
            searchClassDto.setStartDate(startDate);
        }
        if (Objects.nonNull(endDate)) {
            searchClassDto.setEndDate(endDate);
        }
        if (Objects.nonNull(coach)) {
            searchClassDto.setCoach(coach);
        }
        if (Objects.nonNull(notConfirm)) {
            searchClassDto.setNotConfirm(notConfirm);
        }
        if (Objects.nonNull(student)) {
            searchClassDto.setStudent(student);
        }

        return searchClassDto;
    }
}
