package com.demo.app.service.other;

import com.alibaba.fastjson.JSONObject;
import com.demo.app.mapper.other.ApplyMapper;
import com.github.pagehelper.PageHelper;
import com.github.pagehelper.PageInfo;
import enums.ErrorCodeEnum;
import model.dto.del.BatchDeleteDto;
import model.dto.other.ApplyEntity;
import model.dto.other.ApplyStudentEntity;
import model.dto.other.SearchApplyDto;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import result.CommonConstants;
import result.Result;
import util.SearchFilter;

import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

@Service
public class ApplyService {

    @Autowired
    ApplyMapper applyMapper;

    public Result list(SearchFilter searchFilter) {
        SearchApplyDto searchApplyDto = new SearchApplyDto();
        if (Objects.nonNull(searchFilter.getFilters())) {
            searchApplyDto = getSearchApplyDto(searchFilter.getFilters());
        }

        PageHelper.startPage(searchFilter.getPageNum(), searchFilter.getPageSize());
        List<ApplyEntity> applyList = applyMapper.selectApply(searchApplyDto);

        for (ApplyEntity apply : applyList) {
            List<ApplyStudentEntity> applyStudentList = applyMapper.selectApplyStudent(apply.getId());
            apply.setApplyStudent(applyStudentList);
            String studentShow = applyMapper.selectApplyStudentShow(apply.getId());
            apply.setApplyStudentShow(studentShow);
        }

        PageInfo<ApplyEntity> selectApplyPageInfo = new PageInfo<>(applyList);
        return Result.success(selectApplyPageInfo);
    }
    private SearchApplyDto getSearchApplyDto(JSONObject jsonObject) {
        SearchApplyDto searchApplyDto = new SearchApplyDto();
        Timestamp startDate = jsonObject.getTimestamp("startDate");
        Timestamp endDate = jsonObject.getTimestamp("endDate");
        Integer updateUser = jsonObject.getInteger("updateUser");
        Integer courseId = jsonObject.getInteger("courseId");

        if (Objects.nonNull(startDate)) {
            searchApplyDto.setStartDate(startDate);
        }
        if (Objects.nonNull(endDate)) {
            searchApplyDto.setEndDate(endDate);
        }

        if (Objects.nonNull(updateUser)) {
            searchApplyDto.setUpdateUser(updateUser);
        }

        if (Objects.nonNull(courseId)) {
            searchApplyDto.setCourseId(courseId);
        }

        return searchApplyDto;
    }

    @Transactional(rollbackFor = Exception.class)
    public Result insert(ApplyEntity insertApply) {
        // 學員去重；同一課程同一天已報名過的學員不可再報
        List<Integer> studentIds = insertApply.getApplyStudent() == null ? new ArrayList<>()
                : insertApply.getApplyStudent().stream().map(ApplyStudentEntity::getStudentId)
                        .filter(Objects::nonNull).distinct().collect(Collectors.toList());
        if (studentIds.isEmpty()) {
            return Result.failure(ErrorCodeEnum.SYS_ERR_VALIDATION_MISSING_PARAMS.setParam("applyStudent"));
        }
        if (insertApply.getCourseId() != null && insertApply.getApplyDate() != null
                && applyMapper.countDuplicateApply(insertApply.getCourseId(), insertApply.getApplyDate(), studentIds) > 0) {
            return Result.failure(ErrorCodeEnum.APPLY_ERR_DUPLICATED);
        }
        ApplyEntity apply = new ApplyEntity();
        BeanUtils.copyProperties(insertApply, apply);
        int res = applyMapper.insertApply(apply);
        if (res == CommonConstants.DeleteCodeStatus.IS_NOT_DELETE) {
            return Result.failure(ErrorCodeEnum.SYS_ERR_CREATE_FAILED);
        } else {
            ArrayList<ApplyStudentEntity> applyStudent = new ArrayList<>();
            studentIds.forEach((studentId) -> {
                ApplyStudentEntity student = new ApplyStudentEntity();
                student.setApplyId(apply.getId());
                student.setStudentId(studentId);
                applyStudent.add(student);
            });
            int resapplyStudent = applyMapper.insertApplyStudent(applyStudent);
            if (resapplyStudent == CommonConstants.DeleteCodeStatus.IS_NOT_DELETE) {
                ArrayList<Integer> delIds = new ArrayList<>();
                delIds.add(apply.getId());
                applyMapper.deleteBatchIds(delIds);
                return Result.failure(ErrorCodeEnum.SYS_ERR_CREATE_FAILED);
            } else {
                return Result.success();
            }
        }
    }

    @Transactional(rollbackFor = Exception.class)
    public Result del(BatchDeleteDto batchDelete) {
        // 報名學員明細一併刪除，不留孤兒資料
        for (Integer id : batchDelete.getIds()) {
            applyMapper.deleteApplyStudent(id);
        }
        applyMapper.deleteBatchIds(batchDelete.getIds());
        return Result.success();
    }
}
