package com.sentiexception.academic.service;

import com.sentiexception.academic.domain.dto.MaterialDTO;
import com.sentiexception.academic.domain.dto.MaterialVisibilityDTO;
import com.sentiexception.academic.domain.enums.MaterialType;
import com.sentiexception.academic.domain.po.MaterialPO;
import com.sentiexception.academic.domain.query.MaterialRow;
import com.sentiexception.academic.domain.vo.MaterialVO;
import com.sentiexception.academic.mapper.MaterialMapper;
import com.sentiexception.common.auth.Role;
import com.sentiexception.common.exception.BizCode;
import com.sentiexception.common.exception.BizException;
import com.sentiexception.common.result.Page;
import com.sentiexception.file.service.BusinessFileService;
import com.sentiexception.framework.context.CurrentUser;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

@Service
@RequiredArgsConstructor
public class MaterialService {
    private final MaterialMapper mapper;
    private final OfferingAccessService access;
    private final BusinessFileService files;
    private final ObjectMapper json;

    public Page<MaterialVO> list(long offeringId, MaterialType type, int page, int size) {
        var actor = CurrentUser.require();
        access.requireMember(actor, offeringId);
        long offset = Page.offset(page, size);
        String name = type == null ? null : type.name();
        long total = mapper.countMaterials(offeringId, name, actor);
        var items = mapper.findMaterials(offeringId, name, actor, size, offset).stream()
                .map(this::view).toList();
        return new Page<>(items, total, page, size);
    }

    public MaterialVO get(long offeringId, long materialId) {
        var actor = CurrentUser.require();
        access.requireMember(actor, offeringId);
        return view(find(offeringId, materialId, actor.role() == Role.STUDENT));
    }

    @Transactional
    public MaterialVO create(long offeringId, MaterialDTO input) {
        return save(offeringId, null, input);
    }

    @Transactional
    public MaterialVO update(long offeringId, long materialId, MaterialDTO input) {
        return save(offeringId, materialId, input);
    }

    @Transactional
    public MaterialVO visibility(long offeringId, long materialId, MaterialVisibilityDTO input) {
        access.requireManager(CurrentUser.require(), offeringId, true);
        if (input.published() == null) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        int changed = mapper.updateVisibility(input, materialId, offeringId);
        if (changed == 0) {
            find(offeringId, materialId, false);
        }
        return view(find(offeringId, materialId, false));
    }

    private MaterialVO save(long offeringId, Long id, MaterialDTO input) {
        var actor = CurrentUser.require();
        access.requireManager(actor, offeringId, true);
        String title = OfferingService.required(input.title(), 128);
        if (input.type() == null || (input.description() != null && input.description().length() > 8000)
                || (input.type() == MaterialType.SLIDES && input.teachingWeek() == null)
                || (input.teachingWeek() != null && (input.teachingWeek() < 1 || input.teachingWeek() > 53))
                || (input.type() == MaterialType.QUESTION_BANK && input.questionCount() == null)
                || (input.questionCount() != null && input.questionCount() < 0)) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        var points = input.knowledgePoints() == null ? List.<String>of() : input.knowledgePoints();
        if (points.size() > 100 || points.stream().anyMatch(point -> point == null || point.isBlank() || point.length() > 128)) {
            throw new BizException(BizCode.INVALID_REQUEST);
        }
        List<Long> uploadIds = input.uploadIds() == null ? List.of() : input.uploadIds();
        if (id != null) {
            find(offeringId, id, false);
        }
        Set<Long> previous = id == null ? Set.of() : Set.copyOf(attachments(id));
        files.bind(actor.userId(), uploadIds, previous, attachment -> {});
        boolean updating = id != null;
        String knowledgePoints = json.writeValueAsString(points);
        if (!updating) {
            var entity = MaterialPO.builder()
                    .offeringId(offeringId)
                    .type(input.type().name())
                    .title(title)
                    .description(input.description())
                    .teachingWeek(input.teachingWeek())
                    .questionCount(input.questionCount())
                    .knowledgePoints(knowledgePoints)
                    .build();
            mapper.insert(entity);
            id = entity.getId();
        } else {
            mapper.updateMaterial(id, offeringId, input, title, knowledgePoints);
        }
        if (updating) {
            mapper.deleteAttachments(id);
            previous.stream().filter(upload -> !uploadIds.contains(upload)).sorted().forEach(files::release);
        }
        for (int position = 0; position < uploadIds.size(); position++) {
            mapper.insertAttachment(id, uploadIds.get(position), position);
        }
        return view(find(offeringId, id, false));
    }

    private List<Long> attachments(long id) {
        return mapper.findAttachmentIds(id);
    }

    private MaterialRow find(long offeringId, long id, boolean publishedOnly) {
        return mapper.findMaterial(id, offeringId, publishedOnly).orElseThrow(() -> new BizException(BizCode.RESOURCE_NOT_FOUND));
    }

    private MaterialVO view(MaterialRow row) {
        List<String> points = row.knowledgePointsJson() == null ? List.of()
                : json.readValue(row.knowledgePointsJson(), new TypeReference<List<String>>() {});
        return new MaterialVO(row.id(), row.offeringId(), row.type(), row.title(), row.description(), row.teachingWeek(),
                row.questionCount(), points, row.published(), attachments(row.id()).stream().map(files::attachment).toList());
    }
}
