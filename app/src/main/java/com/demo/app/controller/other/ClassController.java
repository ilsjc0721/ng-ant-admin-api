package com.demo.app.controller.other;

import com.alibaba.fastjson.JSONObject;
import com.demo.app.service.permission.HasPermissionService;
import enums.ErrorCodeEnum;
import com.demo.app.service.other.ClassService;
import io.swagger.annotations.Api;
import io.swagger.annotations.ApiOperation;
import model.dto.del.BatchDeleteDto;
import model.dto.other.ClassConfirmRequest;
import model.dto.other.ClassRequest;
import model.dto.sys.user.InsertUserDto;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import result.Result;
import util.SearchFilter;

@RestController
@Validated
@Api(value = "ClassController",tags = "課程排定")
@RequestMapping("/api/class")
public class ClassController {
    private static final String CAN_READ = "@ss.hasPerOrManager('default:system:class') or @ss.hasPer('default:system:class-confirm')";
    private static final String CAN_WRITE = "@ss.hasPerOrManager('default:system:class')";

    @Autowired
    HasPermissionService ss;
    @Autowired
    ClassService classService;

    @PostMapping("/list")
    @ApiOperation(value = "取得排課清單")
    //@PreAuthorize("@ss.hasPer('default:system:course')")
    public Result listClass(@RequestBody @Validated SearchFilter searchFilter) {
        // 看不了全部的人（教練）只能查自己帶的課
        if (!ss.hasPerOrManager("default:system:class") && !ss.hasPer("default:system:class-confirm:list-all")) {
            if (searchFilter.getFilters() == null) {
                searchFilter.setFilters(new JSONObject());
            }
            searchFilter.getFilters().put("coach", ss.currentUserId());
        }
        return classService.list(searchFilter);
    }

    @PostMapping
    @ApiOperation(value = "新增排課")
    @PreAuthorize(CAN_WRITE)
    public Result insertClass(@RequestBody @Validated ClassRequest classRequest) {
        return classService.insertClass(classRequest);
    }

    @PutMapping
    @ApiOperation(value = "修改排課")
    @PreAuthorize(CAN_WRITE)
    public Result updateClass(@RequestBody @Validated ClassRequest classRequest) {
        return classService.updateClass(classRequest);
    }
    @PostMapping("/del")
    @ApiOperation(value = "删除排課")
    @PreAuthorize(CAN_WRITE)
    public Result delClass(@RequestBody @Validated BatchDeleteDto batchDeleteDto) {
        return classService.delClass(batchDeleteDto);
    }

    @PostMapping("/student")
    @ApiOperation(value = "取得學生清單")
    @PreAuthorize(CAN_READ)
    public Result listClassStudent(@RequestBody @Validated SearchFilter searchFilter) {
        return classService.listClassStudent(searchFilter);
    }

    @GetMapping("/student/{id}")
    @ApiOperation(value = "取得學生明細")
    @PreAuthorize(CAN_READ)
    public Result getClassStudentDetail(@PathVariable Integer id) {
        return classService.getClassStudentDetail(id);
    }

    @GetMapping("/detail/{id}")
    @ApiOperation(value = "取得排課明細")
    @PreAuthorize(CAN_READ)
    public Result getClassFee(@PathVariable Integer id) {
        return classService.getClassFee(id);
    }

    @GetMapping("/calendar")
    @ApiOperation(value = "取得月曆")
//    @PreAuthorize("@ss.hasPer('default:system:account')")
    public Result getClassCalendar(@RequestParam Integer id, @RequestParam String classMonth, @RequestParam String classType) {
        // 沒有「看全部月曆」權限的人只能看自己的
        if (!ss.hasPerOrManager("default:system:calendar:all")) {
            id = ss.currentUserId();
            if ("all".equals(classType)) {
                classType = "student";
            }
        }
        return classService.getClassCalendar(id, classMonth, classType);
    }

    @PostMapping("/confirm")
    @ApiOperation(value = "到課確認")
    @PreAuthorize("@ss.hasPer('default:system:class-confirm')")
    public Result confirmClass(@RequestBody @Validated ClassConfirmRequest classConfirmRequest) {
        return classService.confirmClass(classConfirmRequest);
    }

    @PostMapping("/rollback-confirm")
    @ApiOperation(value = "到課取消")
    @PreAuthorize("@ss.hasPer('default:system:class-confirm')")
    public Result rollbackConfirmClass(@RequestBody @Validated ClassConfirmRequest classConfirmRequest) {
        return classService.rollbackConfirmClass(classConfirmRequest);
    }
}
