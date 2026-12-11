package com.aniket.aniketfitness.Controller;

import com.aniket.aniketfitness.Service.MonthlyWindowService;
import com.aniket.aniketfitness.model.BodyMeasurement;
import com.aniket.aniketfitness.model.ClientAsset;
import com.aniket.aniketfitness.repository.BodyMeasurementRepository;
import com.aniket.aniketfitness.repository.ClientAssetRepository;
import jakarta.servlet.http.HttpServletRequest;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

/** Session-isolated CRUD for Measurements, Progress Photos, and Health Reports (open 30th–5th monthly). */
@Controller
public class ClientProgressController {
    private static final ZoneId IST = ZoneId.of("Asia/Kolkata");
    private static final Path UPLOAD_ROOT = Paths.get("uploads", "client-assets");

    private final BodyMeasurementRepository measurements;
    private final ClientAssetRepository assets;
    private final MonthlyWindowService windowService;

    public ClientProgressController(
        BodyMeasurementRepository measurements,
        ClientAssetRepository assets,
        MonthlyWindowService windowService
    ) {
        this.measurements = measurements;
        this.assets = assets;
        this.windowService = windowService;
    }

    @GetMapping("/client/my-progress")
    public String myProgress(HttpServletRequest request, Model model) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) return "redirect:/login?error=auth";
        LocalDate today = LocalDate.now(IST);
        List<BodyMeasurement> all = measurements.findByClientIdOrderByMeasuredAtDesc(uid);
        List<BodyMeasurement> weightEntries = all.stream().filter(m -> m.getWeightKg() != null).toList();

        BigDecimal currentWeight = weightEntries.isEmpty() ? null : weightEntries.get(0).getWeightKg();
        BigDecimal startingWeight = weightEntries.isEmpty() ? null : weightEntries.get(weightEntries.size() - 1).getWeightKg();
        BigDecimal weightDelta = (currentWeight != null && startingWeight != null) ? currentWeight.subtract(startingWeight) : null;

        List<BodyMeasurement> chronological = new ArrayList<>(weightEntries);
        Collections.reverse(chronological);
        DateTimeFormatter lblFmt = DateTimeFormatter.ofPattern("dd MMM", Locale.ENGLISH).withZone(IST);
        List<String> chartLabels = chronological.stream().map(m -> lblFmt.format(m.getMeasuredAt())).toList();
        List<BigDecimal> chartValues = chronological.stream().map(BodyMeasurement::getWeightKg).toList();

        model.addAttribute("weightEntries", weightEntries);
        model.addAttribute("currentWeight", currentWeight);
        model.addAttribute("startingWeight", startingWeight);
        model.addAttribute("weightDelta", weightDelta);
        model.addAttribute("chartLabels", chartLabels);
        model.addAttribute("chartValues", chartValues);
        model.addAttribute("latestMeasurement", all.isEmpty() ? null : all.get(0));
        model.addAttribute("photoCount", assets.findByClientIdAndAssetTypeOrderByCreatedAtDesc(uid, ClientAsset.AssetType.PROGRESS_PHOTO).size());
        model.addAttribute("reportCount", assets.findByClientIdAndAssetTypeOrderByCreatedAtDesc(uid, ClientAsset.AssetType.HEALTH_REPORT).size());
        addWindowAttrs(today, model);
        return "client/my-progress";
    }

    @PostMapping("/client/my-progress/weight")
    public String addWeight(
        HttpServletRequest request,
        @RequestParam BigDecimal weightKg,
        RedirectAttributes ra
    ) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) return "redirect:/login?error=auth";
        if (weightKg == null || weightKg.doubleValue() < 20 || weightKg.doubleValue() > 350) {
            ra.addFlashAttribute("errorMsg", "Enter a valid weight between 20 and 350 kg.");
            return "redirect:/client/my-progress";
        }
        BodyMeasurement m = new BodyMeasurement();
        m.setClientId(uid);
        m.setWeightKg(weightKg);
        measurements.save(m);
        ra.addFlashAttribute("successMsg", "Weight entry saved.");
        return "redirect:/client/my-progress";
    }

    @PostMapping("/client/my-progress/weight/{id}/update")
    public String updateWeight(
        @PathVariable UUID id,
        @RequestParam BigDecimal weightKg,
        HttpServletRequest request,
        RedirectAttributes ra
    ) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) return "redirect:/login?error=auth";
        if (weightKg == null || weightKg.doubleValue() < 20 || weightKg.doubleValue() > 350) {
            ra.addFlashAttribute("errorMsg", "Enter a valid weight between 20 and 350 kg.");
            return "redirect:/client/my-progress";
        }
        measurements.findByIdAndClientId(id, uid).ifPresent(m -> {
            m.setWeightKg(weightKg);
            measurements.save(m);
        });
        ra.addFlashAttribute("successMsg", "Weight entry updated.");
        return "redirect:/client/my-progress";
    }

    @PostMapping("/client/my-progress/weight/{id}/delete")
    public String deleteWeight(@PathVariable UUID id, HttpServletRequest request, RedirectAttributes ra) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) return "redirect:/login?error=auth";
        measurements.findByIdAndClientId(id, uid).ifPresent(measurements::delete);
        ra.addFlashAttribute("successMsg", "Weight entry deleted.");
        return "redirect:/client/my-progress";
    }

    @GetMapping("/client/measurements")
    public String viewMeasurements(HttpServletRequest request, Model model) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) return "redirect:/login?error=auth";
        List<BodyMeasurement> list = measurements.findByClientIdOrderByMeasuredAtDesc(uid);
        model.addAttribute("measurements", list);
        model.addAttribute("latest", list.isEmpty() ? null : list.get(0));
        addWindowAttrs(LocalDate.now(IST), model);
        return "client/measurements";
    }

    @PostMapping("/client/measurements")
    public String saveMeasurement(
        HttpServletRequest request,
        @RequestParam(required = false) BigDecimal armsCm,
        @RequestParam(required = false) BigDecimal chestCm,
        @RequestParam(required = false) BigDecimal waistCm,
        @RequestParam(required = false) BigDecimal hipsCm,
        @RequestParam(required = false) BigDecimal thighsCm,
        @RequestParam(required = false) BigDecimal weightKg,
        RedirectAttributes ra
    ) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) return "redirect:/login?error=auth";
        LocalDate today = LocalDate.now(IST);
        if (!windowService.isWindowOpen(today)) {
            ra.addFlashAttribute("errorMsg", "Measurements are locked. Open only from 30th to 5th of each month.");
            return "redirect:/client/measurements";
        }
        BodyMeasurement m = new BodyMeasurement();
        m.setClientId(uid);
        m.setArmsCm(armsCm);
        m.setChestCm(chestCm);
        m.setWaistCm(waistCm);
        m.setHipsCm(hipsCm);
        m.setThighsCm(thighsCm);
        m.setWeightKg(weightKg);
        measurements.save(m);
        ra.addFlashAttribute("successMsg", "Monthly measurements saved.");
        return "redirect:/client/measurements";
    }

    @PostMapping("/client/measurements/{id}/delete")
    public String deleteMeasurement(@PathVariable UUID id, HttpServletRequest request, RedirectAttributes ra) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) return "redirect:/login?error=auth";
        measurements.findByIdAndClientId(id, uid).ifPresent(measurements::delete);
        ra.addFlashAttribute("successMsg", "Measurement entry deleted.");
        return "redirect:/client/measurements";
    }

    @GetMapping("/client/progress-photos")
    public String viewPhotos(HttpServletRequest request, Model model) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) return "redirect:/login?error=auth";
        LocalDate today = LocalDate.now(IST);
        Instant[] bounds = windowService.currentCycleBounds(today, IST);
        boolean alreadyUploaded = assets.existsByClientIdAndAssetTypeAndCreatedAtBetween(
            uid, ClientAsset.AssetType.PROGRESS_PHOTO, bounds[0], bounds[1]
        );
        model.addAttribute("photos", assets.findByClientIdAndAssetTypeOrderByCreatedAtDesc(uid, ClientAsset.AssetType.PROGRESS_PHOTO));
        model.addAttribute("photoUploadedThisMonth", alreadyUploaded);
        addWindowAttrs(today, model);
        return "client/progress-photos";
    }

    @PostMapping("/client/progress-photos")
    public String uploadPhoto(
        HttpServletRequest request,
        @RequestParam("file") MultipartFile file,
        @RequestParam(defaultValue = "Front View") String viewLabel,
        RedirectAttributes ra
    ) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) return "redirect:/login?error=auth";
        LocalDate today = LocalDate.now(IST);
        if (!windowService.isWindowOpen(today)) {
            ra.addFlashAttribute("errorMsg", "Progress photos are locked. Open only from 30th to 5th of each month.");
            return "redirect:/client/progress-photos";
        }
        Instant[] bounds = windowService.currentCycleBounds(today, IST);
        if (assets.existsByClientIdAndAssetTypeAndCreatedAtBetween(uid, ClientAsset.AssetType.PROGRESS_PHOTO, bounds[0], bounds[1])) {
            ra.addFlashAttribute("errorMsg", "You have already uploaded a photo for this month. Next upload opens next month.");
            return "redirect:/client/progress-photos";
        }
        return storeAsset(uid, file, ClientAsset.AssetType.PROGRESS_PHOTO, viewLabel, today, ra, "/client/progress-photos");
    }

    @GetMapping("/client/health-reports")
    public String viewReports(HttpServletRequest request, Model model) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) return "redirect:/login?error=auth";
        model.addAttribute("reports", assets.findByClientIdAndAssetTypeOrderByCreatedAtDesc(uid, ClientAsset.AssetType.HEALTH_REPORT));
        addWindowAttrs(LocalDate.now(IST), model);
        return "client/health-reports";
    }

    @PostMapping("/client/health-reports")
    public String uploadReport(
        HttpServletRequest request,
        @RequestParam("file") MultipartFile file,
        RedirectAttributes ra
    ) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) return "redirect:/login?error=auth";
        LocalDate today = LocalDate.now(IST);
        if (!windowService.isWindowOpen(today)) {
            ra.addFlashAttribute("errorMsg", "Health reports are locked. Open only from 30th to 5th of each month.");
            return "redirect:/client/health-reports";
        }
        return storeAsset(uid, file, ClientAsset.AssetType.HEALTH_REPORT, "Health Report", today, ra, "/client/health-reports");
    }

    @PostMapping("/client/health-reports/{id}/delete")
    public String deleteReport(@PathVariable UUID id, HttpServletRequest request, RedirectAttributes ra) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) return "redirect:/login?error=auth";
        assets.findByIdAndClientId(id, uid).ifPresent(asset -> {
            try { Files.deleteIfExists(Paths.get(asset.getObjectKey())); } catch (IOException ignored) { }
            assets.delete(asset);
        });
        ra.addFlashAttribute("successMsg", "Report deleted.");
        return "redirect:/client/health-reports";
    }

    @GetMapping("/client/assets/{id}/download")
    public ResponseEntity<Resource> downloadAsset(@PathVariable UUID id, HttpServletRequest request) {
        UUID uid = DashboardController.sessionUserId(request);
        if (uid == null) return ResponseEntity.status(401).build();
        ClientAsset asset = assets.findByIdAndClientId(id, uid).orElse(null);
        if (asset == null) return ResponseEntity.notFound().build();
        Path path = Paths.get(asset.getObjectKey());
        if (!Files.exists(path)) return ResponseEntity.notFound().build();
        MediaType type = MediaType.APPLICATION_OCTET_STREAM;
        try { type = MediaType.parseMediaType(asset.getMimeType()); } catch (Exception ignored) { }
        return ResponseEntity.ok()
            .contentType(type)
            .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + (asset.getOriginalName() == null ? "file" : asset.getOriginalName()) + "\"")
            .body(new FileSystemResource(path));
    }

    private String storeAsset(
        UUID uid, MultipartFile file, ClientAsset.AssetType type, String description,
        LocalDate today, RedirectAttributes ra, String redirectPath
    ) {
        if (file == null || file.isEmpty()) {
            ra.addFlashAttribute("errorMsg", "Please choose a valid file.");
            return "redirect:" + redirectPath;
        }
        try {
            Path userDir = UPLOAD_ROOT.resolve(uid.toString());
            Files.createDirectories(userDir);
            String safeName = (file.getOriginalFilename() == null ? "upload" : file.getOriginalFilename()).replaceAll("[^a-zA-Z0-9._-]", "_");
            Path target = userDir.resolve(UUID.randomUUID() + "_" + safeName);
            Files.write(target, file.getBytes());

            ClientAsset asset = new ClientAsset();
            asset.setClientId(uid);
            asset.setAssetType(type);
            asset.setObjectKey(target.toString());
            asset.setOriginalName(safeName);
            asset.setMimeType(file.getContentType() != null ? file.getContentType() : "application/octet-stream");
            asset.setByteSize(file.getSize());
            asset.setCapturedAt(today);
            asset.setDescription(description);
            assets.save(asset);
            ra.addFlashAttribute("successMsg", "Uploaded successfully.");
        } catch (IOException ex) {
            ra.addFlashAttribute("errorMsg", "Could not save file. Please try again.");
        }
        return "redirect:" + redirectPath;
    }

    private void addWindowAttrs(LocalDate today, Model model) {
        boolean open = windowService.isWindowOpen(today);
        model.addAttribute("windowOpen", open);
        model.addAttribute("nextOpenDate", windowService.nextOpenDateLabel(today));
    }

    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public String handleMaxUploadSize(HttpServletRequest request, RedirectAttributes ra) {
        ra.addFlashAttribute("errorMsg", "File is too large. Maximum allowed size is 10 MB.");
        String referer = request.getHeader("Referer");
        if (referer != null && referer.contains("/client/progress-photos")) return "redirect:/client/progress-photos";
        return "redirect:/client/health-reports";
    }
}
