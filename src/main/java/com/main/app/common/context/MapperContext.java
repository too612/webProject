package com.main.app.common.context;

/** Mapper에서 검증된 요청 컨텍스트를 공통 접두어의 루트 필드로 사용한다. */
public interface MapperContext {
    RequestContext context();

    default long ctxTenantId() { return context().scope().tenantId(); }

    default long ctxBranchId() { return context().scope().branchId(); }

    default String ctxActorId() { return context().actorId(); }

    default String ctxClientIp() { return context().clientIp(); }

    default String ctxEmployeeNo() { return context().employeeNo(); }
}
