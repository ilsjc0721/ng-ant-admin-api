package com.demo.app.controller.other;

import com.alibaba.fastjson.JSONObject;
import com.demo.app.mapper.other.ApplyMapper;
import com.demo.app.mapper.user.UserMapper;
import com.demo.app.service.permission.HasPermissionService;
import enums.ErrorCodeEnum;
import com.demo.app.service.other.ApplyService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import model.dto.del.BatchDeleteDto;
import model.dto.other.ApplyEntity;
import model.dto.other.ApplyStudentEntity;
import model.dto.other.SearchApplyDto;
import model.vo.sys.UserChildVo;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import result.Result;
import util.SearchFilter;

import java.util.Set;
import java.util.stream.Collectors;

@RestController
@Validated
@Api(value = "ApplyController",tags = "課程報名")
@RequestMapping("/api/apply")
public class ApplyController {

    @Autowired
    ApplyService applyService;

    @Autowired
    HasPermissionService ss;

    @Autowired
    ApplyMapper applyMapper;

    @Autowired
    UserMapper userMapper;

    /** 能看、能管所有人報名的人：報名查詢頁的使用者或管理者 */
    private boolean canManageAll() {
        return ss.hasPerOrManager("default:system:apply-query");
    }

    @PostMapping("/list")
    @ApiOperation(value = "取得報名資料")
    //@PreAuthorize("@ss.hasPer('default:system:apply')")
    public Result listApply(@RequestBody @Validated SearchFilter searchFilter) {
        if (!canManageAll()) {
            if (searchFilter.getFilters() == null) {
                searchFilter.setFilters(new JSONObject());
            }
            searchFilter.getFilters().put("updateUser", ss.currentUserId());
        }
        return applyService.list(searchFilter);
    }

    @PostMapping
    @ApiOperation(value = "新增報名")
//    @PreAuthorize("@ss.hasPer('default:system:apply:add')")
    public Result insertApply(@RequestBody @Validated ApplyEntity insertApply) {
        if (!canManageAll()) {
            // 家長只能用自己的名義、替自己的小孩報名
            Integer self = ss.currentUserId();
            insertApply.setUpdateUser(self);
            Set<Integer> ownChildIds = userMapper.selectUserChildByParentId(self).stream().map(UserChildVo::getId).collect(Collectors.toSet());
            if (insertApply.getApplyStudent() != null) {
                for (ApplyStudentEntity student : insertApply.getApplyStudent()) {
                    if (!ownChildIds.contains(student.getStudentId())) {
                        return Result.failure(ErrorCodeEnum.SYS_ERR_NO_PERMISSION);
                    }
                }
            }
        }
        return applyService.insert(insertApply);
    }

    @PostMapping("/del")
    @ApiOperation(value = "刪除報名")
//    @PreAuthorize("@ss.hasPer('default:system:apply:del')")
    public Result delApply(@RequestBody @Validated BatchDeleteDto batchDelete) {
        if (!canManageAll()) {
            // 只能刪自己送出的報名
            Integer self = ss.currentUserId();
            SearchApplyDto ownFilter = new SearchApplyDto();
            ownFilter.setUpdateUser(self);
            Set<Integer> ownIds = applyMapper.selectApply(ownFilter).stream().map(ApplyEntity::getId).collect(Collectors.toSet());
            if (!ownIds.containsAll(batchDelete.getIds())) {
                return Result.failure(ErrorCodeEnum.SYS_ERR_NO_PERMISSION);
            }
        }
        return applyService.del(batchDelete);
    }

//    @PutMapping
//    @ApiOperation(value = "修改報名資料")
////    @PreAuthorize("@ss.hasPer('default:system:apply:edit')")
//    public Result updateApply(@RequestBody @Validated ApplyEntity updateApply) {
//        return applyService.update(updateApply);
//    }
}
