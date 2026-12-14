package com.hrms.backend.payroll.controller;

import com.hrms.backend.payroll.service.PayslipService;

import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/payroll")
public class PayslipController {

    private final PayslipService payslipService;

    public PayslipController(
            PayslipService payslipService) {

        this.payslipService = payslipService;
    }

    @GetMapping("/{payrollId}/payslip")
    public ResponseEntity<byte[]> downloadPayslip(
            @PathVariable Integer payrollId) {

        byte[] pdf = payslipService.generateMyPayslip(
                payrollId
        );

        String fileName =
                "Payslip_" + payrollId + ".pdf";

        return ResponseEntity.ok()

                .contentType(
                        MediaType.APPLICATION_PDF
                )

                .header(
                        HttpHeaders.CONTENT_DISPOSITION,
                        ContentDisposition.attachment()
                                .filename(fileName)
                                .build()
                                .toString()
                )

                .cacheControl(
                        CacheControl.noStore()
                )

                .contentLength(pdf.length)

                .body(pdf);
    }
}