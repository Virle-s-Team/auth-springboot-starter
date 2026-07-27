package cool.auv.authspringbootstarter.vm;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

/**
 * 后台动态路由接口响应。
 *
 * <p>保留 data 外层以兼容前端现有 generateRoutesAtBack 实现。</p>
 */
@Getter
@Setter
@Accessors(chain = true)
public class RouteListVM {

    private List<RouteVM> data = new ArrayList<>();
}
