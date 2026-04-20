package com.demo.api;

import java.io.Serializable;
import java.util.Objects;
import java.util.Set;

/**
 * 文章里的最小 DTO。
 * 其中 {@code statusCodeSet} 是本次实验里会被多个元素共享引用的那个字段。
 */
public class StatusQuery implements Serializable {

    private static final long serialVersionUID = 1L;

    private String sn;
    private Set<String> statusCodeSet;

    public StatusQuery() {
    }

    public StatusQuery(String sn, Set<String> statusCodeSet) {
        this.sn = sn;
        this.statusCodeSet = statusCodeSet;
    }

    public String getSn() {
        return sn;
    }

    public void setSn(String sn) {
        this.sn = sn;
    }

    public Set<String> getStatusCodeSet() {
        return statusCodeSet;
    }

    public void setStatusCodeSet(Set<String> statusCodeSet) {
        this.statusCodeSet = statusCodeSet;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof StatusQuery)) {
            return false;
        }
        StatusQuery that = (StatusQuery) o;
        return Objects.equals(sn, that.sn)
                && Objects.equals(statusCodeSet, that.statusCodeSet);
    }

    @Override
    public int hashCode() {
        // 故意保留全字段参与计算，尽量贴近原始问题里 DTO 使用 @Data 的行为。
        return Objects.hash(sn, statusCodeSet);
    }

    @Override
    public String toString() {
        return "StatusQuery{"
                + "sn='" + sn + '\''
                + ", statusCodeSet=" + statusCodeSet
                + '}';
    }
}
