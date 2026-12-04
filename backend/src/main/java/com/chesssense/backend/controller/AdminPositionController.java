package com.chesssense.backend.controller;

import com.chesssense.backend.dto.PositionAdminResponse;
import com.chesssense.backend.dto.PositionImportReport;
import com.chesssense.backend.dto.PositionImportRequest;
import com.chesssense.backend.dto.PositionRequest;
import com.chesssense.backend.service.PositionImportService;
import com.chesssense.backend.service.PositionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/** Administration of curated positions, including reference answers. ADMIN-only from M5. */
@RestController
@RequestMapping("/api/admin/positions")
@Tag(name = "Positions (admin)", description = "Full CRUD on curated positions, including reference answers")
public class AdminPositionController {

    private final PositionService service;
    private final PositionImportService importer;

    public AdminPositionController(PositionService service, PositionImportService importer) {
        this.service = service;
        this.importer = importer;
    }

    @Operation(summary = "Import curated positions (all-or-nothing)",
        description = "Validates every item first: playable FEN, legal reference lines, known categories, "
            + "no duplicate FEN in the file. Any problem rejects the whole file with a list of problems. "
            + "Positions whose FEN already exists are skipped, never overwritten.")
    @ApiResponse(responseCode = "200", description = "Imported; skipped positions are listed")
    @ApiResponse(responseCode = "400", description = "Problems found, nothing imported")
    @PostMapping("/import")
    public PositionImportReport importPositions(@Valid @RequestBody PositionImportRequest request) {
        return importer.importPositions(request);
    }

    @Operation(summary = "List positions with reference answers")
    @GetMapping
    public List<PositionAdminResponse> list() {
        return service.listForAdmin();
    }

    @Operation(summary = "Get one position with its reference answer")
    @ApiResponse(responseCode = "200", description = "Position found")
    @ApiResponse(responseCode = "404", description = "No position with this id")
    @GetMapping("/{id}")
    public PositionAdminResponse get(@PathVariable Long id) {
        return service.getForAdmin(id);
    }

    @Operation(summary = "Create a position")
    @ApiResponse(responseCode = "201", description = "Position created")
    @ApiResponse(responseCode = "400", description = "Validation failed or unknown category id")
    @ApiResponse(responseCode = "409", description = "A position with this FEN already exists")
    @PostMapping
    public ResponseEntity<PositionAdminResponse> create(@Valid @RequestBody PositionRequest request) {
        PositionAdminResponse created = service.create(request);
        return ResponseEntity.created(URI.create("/api/admin/positions/" + created.id())).body(created);
    }

    @Operation(summary = "Replace a position")
    @ApiResponse(responseCode = "200", description = "Position updated")
    @ApiResponse(responseCode = "400", description = "Validation failed or unknown category id")
    @ApiResponse(responseCode = "404", description = "No position with this id")
    @ApiResponse(responseCode = "409", description = "Another position already has this FEN")
    @PutMapping("/{id}")
    public PositionAdminResponse update(@PathVariable Long id, @Valid @RequestBody PositionRequest request) {
        return service.update(id, request);
    }

    @Operation(summary = "Delete a position that is not part of any session")
    @ApiResponse(responseCode = "204", description = "Position deleted")
    @ApiResponse(responseCode = "404", description = "No position with this id")
    @ApiResponse(responseCode = "409", description = "Position is part of training sessions")
    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable Long id) {
        service.delete(id);
    }
}
