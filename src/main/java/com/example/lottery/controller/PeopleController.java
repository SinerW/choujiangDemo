package com.example.lottery.controller;

import com.example.lottery.common.ApiResult;
import com.example.lottery.model.People;
import com.example.lottery.service.PeopleService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

/**
 * 人员管理 REST 接口（people 表 CRUD）。
 * 安全约定：统一用 POST（参数不进 URL、PUT/DELETE 不经过网关/安全设备拦截），
 * 动作靠路径后缀区分：/list /{id} /code/{code} /openid/{openid} /{id}/update /{id}/delete。
 * 鉴权约定同 DrawController：管理端暂不校验（内网/开发期假定可信）。
 */
@RestController
@RequestMapping("/api/admin/people")
@RequiredArgsConstructor
public class PeopleController {

    /** 合法的员工类型取值：0 员工 / 1 访客 / 2 老板 */
    private static final List<Integer> VALID_TYPES = Arrays.asList(
            People.TYPE_STAFF, People.TYPE_VISITOR, People.TYPE_BOSS);
    /** 合法的部门取值：0 研发 / 1 商务 / 2 财务 / 4 总经办 */
    private static final List<Integer> VALID_COMS = Arrays.asList(
            People.COM_RD, People.COM_BUSINESS, People.COM_FINANCE, People.COM_OFFICE);

    private final PeopleService peopleService;

    /** 新增人员 */
    @PostMapping
    public ApiResult<People> create(@RequestBody People people) {
        if (people.getPeopleName() == null || people.getPeopleName().isEmpty()) {
            return ApiResult.fail("员工姓名不能为空");
        }
        if (people.getPeopleType() != null && !VALID_TYPES.contains(people.getPeopleType())) {
            return ApiResult.fail("员工类型非法，仅支持 0(员工)/1(访客)/2(老板)");
        }
        if (people.getPeopleCom() != null && !VALID_COMS.contains(people.getPeopleCom())) {
            return ApiResult.fail("部门非法，仅支持 0(研发)/1(商务)/2(财务)/4(总经办)");
        }
        try {
            return ApiResult.ok(peopleService.create(people));
        } catch (IllegalStateException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 人员列表：可按类型过滤，不传 type 查全部 */
    @PostMapping("/list")
    public ApiResult<List<People>> list(@RequestParam(required = false) String type) {
        try {
            List<People> list = (type == null) ? peopleService.listAll()
                    : peopleService.listByType(Integer.valueOf(type));
            return ApiResult.ok(list);
        } catch (NumberFormatException e) {
            return ApiResult.fail("type 参数需为数字：0(员工)/1(访客)/2(老板)");
        }
    }

    /** 人员详情 */
    @PostMapping("/{id}")
    public ApiResult<People> detail(@PathVariable Long id) {
        try {
            return ApiResult.ok(peopleService.getById(id));
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 按员工编码查（走 idx_1 索引） */
    @PostMapping("/code/{code}")
    public ApiResult<People> byCode(@PathVariable String code) {
        try {
            return ApiResult.ok(peopleService.getByCode(code));
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 按 openId 查（抽奖场景：登录态换人员信息） */
    @PostMapping("/openid/{openid}")
    public ApiResult<People> byOpenId(@PathVariable String openid) {
        try {
            return ApiResult.ok(peopleService.getByOpenId(openid));
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 更新人员（仅覆盖请求里传了的字段） */
    @PostMapping("/{id}/update")
    public ApiResult<People> update(@PathVariable Long id, @RequestBody People patch) {
        if (patch.getPeopleType() != null && !VALID_TYPES.contains(patch.getPeopleType())) {
            return ApiResult.fail("员工类型非法，仅支持 0(员工)/1(访客)/2(老板)");
        }
        if (patch.getPeopleCom() != null && !VALID_COMS.contains(patch.getPeopleCom())) {
            return ApiResult.fail("部门非法，仅支持 0(研发)/1(商务)/2(财务)/4(总经办)");
        }
        try {
            return ApiResult.ok(peopleService.update(id, patch));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ApiResult.fail(e.getMessage());
        }
    }

    /** 删除人员 */
    @PostMapping("/{id}/delete")
    public ApiResult<Void> delete(@PathVariable Long id) {
        try {
            peopleService.delete(id);
            return ApiResult.ok();
        } catch (IllegalArgumentException e) {
            return ApiResult.fail(e.getMessage());
        }
    }
}
