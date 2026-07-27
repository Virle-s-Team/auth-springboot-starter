package cool.auv.authspringbootstarter.vm;

import lombok.Getter;
import lombok.Setter;
import lombok.experimental.Accessors;

import java.util.ArrayList;
import java.util.List;

/**
 * 后台动态路由视图模型。
 *
 * <p>字段结构与 Fantastic Admin 的后台路由模式保持一致，前端可以直接将
 * component 字符串映射为本地 views 目录中的 Vue 组件。</p>
 */
@Getter
@Setter
@Accessors(chain = true)
public class RouteVM {

    private String path;

    private String name;

    private String component;

    private String redirect;

    private Meta meta;

    private List<RouteVM> children = new ArrayList<>();

    @Getter
    @Setter
    @Accessors(chain = true)
    public static class Meta {

        private String title;

        private String icon;

        private String auth;

        private Boolean menu;

        private String link;
    }
}
