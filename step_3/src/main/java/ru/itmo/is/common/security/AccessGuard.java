package ru.itmo.is.common.security;

import org.springframework.stereotype.Component;
import ru.itmo.is.common.api.UserRole;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;

/** Проверки роли/точки в сервисах (PLAYBOOK §8.5, REQ A-1/A-2). */
@Component
public class AccessGuard {

    public void requireEmployeeSpot(AppPrincipal principal) {
        if (principal.role() != UserRole.MANAGER && principal.spotId() == null) {
            throw forbidden("Сотрудник не привязан к точке проката");
        }
    }

    public void requireSameSpot(AppPrincipal principal, Long objectSpotId) {
        if (principal.role() == UserRole.MANAGER) {
            return;
        }
        if (principal.spotId() == null || objectSpotId == null
                || !principal.spotId().equals(objectSpotId)) {
            throw forbidden("Объект принадлежит другой точке проката");
        }
    }

    public Long effectiveSpotFilter(AppPrincipal principal, Long requestedSpotId) {
        if (principal.role() == UserRole.MANAGER) {
            return requestedSpotId;
        }
        if (principal.spotId() == null) {
            throw forbidden("Сотрудник не привязан к точке проката");
        }
        return principal.spotId();
    }

    private static ApiException forbidden(String detail) {
        return new ApiException(ErrorCode.FORBIDDEN, detail);
    }
}