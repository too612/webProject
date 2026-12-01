package com.main.app.official.news.gallery;

import com.main.app.common.dto.ApiResponse;
import com.main.app.official.news.gallery.dto.GalleryDto;
import com.main.app.official.news.gallery.dto.GalleryRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;

@RestController("newsGalleryController")
@RequestMapping("/api/official/news/gallery")
@RequiredArgsConstructor
public class GalleryController {
    private final GalleryService galleryService;

    @GetMapping
    public ApiResponse<GalleryDto> getInfo() { return ApiResponse.ok(galleryService.getInfo()); }

    @PostMapping
    public ApiResponse<Void> setCreate(@RequestBody GalleryRequest request) {
        galleryService.setCreate(request);
        return ApiResponse.ok(null, "갤러리 정보를 등록했습니다.");
    }

    @PutMapping
    public ApiResponse<Void> setUpdate(@RequestBody GalleryRequest request) {
        galleryService.setUpdate(request);
        return ApiResponse.ok(null, "갤러리 정보를 수정했습니다.");
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delRemove(@PathVariable String id) {
        galleryService.delRemove(id);
        return ApiResponse.ok(null, "갤러리 정보를 삭제했습니다.");
    }
}