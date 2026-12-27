package com.hsbc.hbap.obssop.pib.postlogon.api.controller;

import com.hsbc.hbap.obssop.pib.postlogon.api.exception.CreateApiException;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateResponse;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.FieldError;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.create.CreateTableSpec;
import com.hsbc.hbap.obssop.pib.postlogon.api.model.table.TableListResponse;
import com.hsbc.hbap.obssop.pib.postlogon.api.service.TableCrudService;
import com.hsbc.hbap.obssop.pib.postlogon.api.validator.TableQueryValidator;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Four metadata-driven endpoints covering all six tables; GETs stay open. */
@RestController
public class TableController {

    private final TableQueryValidator queryValidator;
    private final TableCrudService crudService;

    public TableController(TableQueryValidator queryValidator, TableCrudService crudService) {
        this.queryValidator = queryValidator;
        this.crudService = crudService;
    }

    @GetMapping("/api/tables/{table}")
    public ResponseEntity<TableListResponse> list(@PathVariable String table,
                                                  HttpServletRequest rawRequest,
                                                  @RequestParam(required = false) String page,
                                                  @RequestParam(required = false) String size,
                                                  @RequestParam(required = false) String sort,
                                                  @RequestParam(required = false) List<String> filter) {
        assertCleanPath(rawRequest, table);
        return ResponseEntity.ok(crudService.list(
                queryValidator.validateQuery(table, page, size, sort, filter)));
    }

    @GetMapping("/api/tables/{table}/{id}")
    public ResponseEntity<CreateResponse> detail(@PathVariable String table, @PathVariable long id,
                                                 HttpServletRequest rawRequest) {
        assertCleanPath(rawRequest, table);
        CreateTableSpec spec = queryValidator.validateTable(table);
        return ResponseEntity.ok(crudService.detail(spec, id));
    }

    @PutMapping("/api/tables/{table}/{id}")
    public ResponseEntity<CreateResponse> update(@PathVariable String table, @PathVariable long id,
                                                 @RequestBody(required = false) Map<String, Object> body,
                                                 HttpServletRequest rawRequest) {
        assertCleanPath(rawRequest, table);
        CreateTableSpec spec = queryValidator.validateTable(table);
        return ResponseEntity.ok(crudService.update(spec, id, body));
    }

    @DeleteMapping("/api/tables/{table}/{id}")
    public ResponseEntity<CreateResponse> delete(@PathVariable String table, @PathVariable long id,
                                                 HttpServletRequest rawRequest) {
        assertCleanPath(rawRequest, table);
        CreateTableSpec spec = queryValidator.validateTable(table);
        return ResponseEntity.ok(crudService.delete(spec, id));
    }

    /**
     * Defense in depth: Spring strips matrix variables after ';' before binding
     * {@code @PathVariable}, so compare the raw (still encoded) URI segment with the bound
     * table name and reject any mismatch as an unknown table.
     */
    private static void assertCleanPath(HttpServletRequest request, String table) {
        String uri = request == null || request.getRequestURI() == null ? "" : request.getRequestURI();
        int index = uri.indexOf("/api/tables/");
        if (index < 0) {
            return;
        }
        String remainder = uri.substring(index + "/api/tables/".length());
        String rawSegment = remainder.split("/", 2)[0];
        String decoded = URLDecoder.decode(rawSegment, StandardCharsets.UTF_8);
        if (!table.equals(decoded)) {
            throw CreateApiException.badRequest(List.of(new FieldError("table", "UNKNOWN_FIELD",
                    "Unknown table: " + decoded)));
        }
    }
}
