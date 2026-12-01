package com.main.app.official;

import com.main.app.official.news.gallery.GalleryController;
import com.main.app.official.news.gallery.GalleryMapper;
import com.main.app.official.news.gallery.GalleryService;
import com.main.app.official.news.gallery.dto.GalleryDto;
import com.main.app.official.news.gallery.dto.GalleryRequest;
import com.main.app.official.news.nextsteps.NextstepsController;
import com.main.app.official.news.nextsteps.NextstepsMapper;
import com.main.app.official.news.nextsteps.NextstepsService;
import com.main.app.official.news.nextsteps.dto.NextstepsDto;
import com.main.app.official.news.nextsteps.dto.NextstepsRequest;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 갤러리·새가족안내 자리표시자 API가 기존 URL과 표준 메서드명을 유지하는지 확인한다.
 * 두 기능의 Mapper SQL은 여전히 SELECT 1 자리표시자이며 실제 저장 로직 검증이 아니다.
 */
class NewsPlaceholderDomainTest {

    @Test
    void galleryKeepsExistingUrlsAndUsesStandardMethodNames() throws Exception {
        GalleryMapper mapper = mock(GalleryMapper.class);
        GalleryDto dto = new GalleryDto();
        dto.setTitle("Gallery");
        dto.setContent("Gallery content template");
        when(mapper.selectGallery()).thenReturn(dto);
        when(mapper.insertGallery(any(GalleryRequest.class))).thenReturn(1);
        when(mapper.updateGallery(any(GalleryRequest.class))).thenReturn(1);
        when(mapper.deleteGallery("7")).thenReturn(1);

        var mvc = MockMvcBuilders
                .standaloneSetup(new GalleryController(new GalleryService(mapper)))
                .build();

        mvc.perform(get("/api/official/news/gallery"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.title").value("Gallery"));

        mvc.perform(post("/api/official/news/gallery")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"new album\",\"content\":\"body\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("갤러리 정보를 등록했습니다."));

        mvc.perform(put("/api/official/news/gallery")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"edited album\",\"content\":\"body\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("갤러리 정보를 수정했습니다."));

        mvc.perform(delete("/api/official/news/gallery/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("갤러리 정보를 삭제했습니다."));

        verify(mapper).selectGallery();
        verify(mapper).insertGallery(any(GalleryRequest.class));
        verify(mapper).updateGallery(any(GalleryRequest.class));
        verify(mapper).deleteGallery("7");

        assertStandardMethodNames(GalleryController.class, GalleryService.class, GalleryRequest.class);
        assertFalse(hasPublicMethod(GalleryService.class, "getGallery"));
        assertFalse(hasPublicMethod(GalleryService.class, "createGallery", GalleryRequest.class));
    }

    @Test
    void nextstepsKeepsExistingUrlsAndUsesStandardMethodNames() throws Exception {
        NextstepsMapper mapper = mock(NextstepsMapper.class);
        NextstepsDto dto = new NextstepsDto();
        dto.setTitle("Nextsteps");
        dto.setContent("Nextsteps content template");
        when(mapper.selectNextsteps()).thenReturn(dto);
        when(mapper.insertNextsteps(any(NextstepsRequest.class))).thenReturn(1);
        when(mapper.updateNextsteps(any(NextstepsRequest.class))).thenReturn(1);
        when(mapper.deleteNextsteps("9")).thenReturn(1);

        var mvc = MockMvcBuilders
                .standaloneSetup(new NextstepsController(new NextstepsService(mapper)))
                .build();

        mvc.perform(get("/api/official/news/nextsteps"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.title").value("Nextsteps"));

        mvc.perform(post("/api/official/news/nextsteps")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"new guide\",\"content\":\"body\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("새가족안내를 등록했습니다."));

        mvc.perform(put("/api/official/news/nextsteps")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"edited guide\",\"content\":\"body\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("새가족안내를 수정했습니다."));

        mvc.perform(delete("/api/official/news/nextsteps/9"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.message").value("새가족안내를 삭제했습니다."));

        verify(mapper).selectNextsteps();
        verify(mapper).insertNextsteps(any(NextstepsRequest.class));
        verify(mapper).updateNextsteps(any(NextstepsRequest.class));
        verify(mapper).deleteNextsteps("9");

        assertStandardMethodNames(NextstepsController.class, NextstepsService.class, NextstepsRequest.class);
        assertFalse(hasPublicMethod(NextstepsService.class, "getNextsteps"));
        assertFalse(hasPublicMethod(NextstepsService.class, "createNextsteps", NextstepsRequest.class));
    }

    private void assertStandardMethodNames(Class<?> controller, Class<?> service, Class<?> requestType) {
        assertTrue(hasPublicMethod(controller, "getInfo"));
        assertTrue(hasPublicMethod(controller, "setCreate", requestType));
        assertTrue(hasPublicMethod(controller, "setUpdate", requestType));
        assertTrue(hasPublicMethod(controller, "delRemove", String.class));

        assertTrue(hasPublicMethod(service, "getInfo"));
        assertTrue(hasPublicMethod(service, "setCreate", requestType));
        assertTrue(hasPublicMethod(service, "setUpdate", requestType));
        assertTrue(hasPublicMethod(service, "delRemove", String.class));
    }

    private boolean hasPublicMethod(Class<?> type, String name, Class<?>... parameterTypes) {
        try {
            return java.lang.reflect.Modifier.isPublic(type.getMethod(name, parameterTypes).getModifiers());
        } catch (NoSuchMethodException e) {
            return false;
        }
    }
}
