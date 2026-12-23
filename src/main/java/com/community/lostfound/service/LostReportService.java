package com.community.lostfound.service;

import com.community.lostfound.dto.CreateLostReportRequest;
import com.community.lostfound.entity.AppUser;
import com.community.lostfound.entity.LostReport;
import com.community.lostfound.repository.AppUserRepository;
import com.community.lostfound.repository.LostReportRepository;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class LostReportService {

    private final LostReportRepository lostReportRepository;
    private final AppUserRepository users;

    public LostReportService(LostReportRepository lostReportRepository, AppUserRepository users) {
        this.lostReportRepository = lostReportRepository;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public List<LostReport> listLostReports(Authentication authentication) {
        if (authentication.getAuthorities().contains(new SimpleGrantedAuthority("ROLE_FRONT_DESK"))) {
            return lostReportRepository.findAll(Sort.by(Sort.Direction.DESC, "id"));
        }
        return lostReportRepository.findByResidentOrderByIdDesc(requireResident(authentication));
    }

    @Transactional
    public LostReport createLostReport(CreateLostReportRequest request, Authentication authentication) {
        LostReport report = new LostReport(
                request.category(),
                request.location(),
                request.lostDate(),
                request.privateDetail(),
                requireResident(authentication)
        );
        return lostReportRepository.save(report);
    }

    private AppUser requireResident(Authentication authentication) {
        return users.findByEmailIgnoreCase(authentication.getName())
                .filter(user -> user.getRole() == AppUser.Role.RESIDENT)
                .orElseThrow(() -> new AccessDeniedException("Resident account required"));
    }
}
