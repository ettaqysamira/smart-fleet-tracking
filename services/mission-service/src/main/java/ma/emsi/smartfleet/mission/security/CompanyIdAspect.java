package ma.emsi.smartfleet.mission.security;

import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.annotation.Before;
import org.springframework.stereotype.Component;

/** Aspect central : vérifie la présence du contexte entreprise avant tout appel service. */
@Aspect
@Component
public class CompanyIdAspect {

    @Before("@within(ma.emsi.smartfleet.mission.security.CompanyScoped)")
    public void checkCompany() {
        CompanyContext.require();
    }
}
