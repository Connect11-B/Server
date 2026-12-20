package com.connect11.server.global.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class ItemCategoryPropertiesTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(TestConfig.class);

    @Test
    void 카테고리_목록이_없거나_빈_이름이_있으면_서버가_시작되지_않는다() {
        runner.run(context -> assertThat(context).hasFailed());
        runner.withPropertyValues("app.item.categories[0]=전자기기", "app.item.categories[1]= ")
                .run(context -> assertThat(context).hasFailed());
    }

    @Test
    void 카테고리_목록을_설정한_순서대로_읽는다() {
        runner.withPropertyValues("app.item.categories[0]=전자기기", "app.item.categories[1]=기타")
                .run(context -> assertThat(context.getBean(ItemCategoryProperties.class).categories())
                        .containsExactly("전자기기", "기타"));
    }

    @EnableConfigurationProperties(ItemCategoryProperties.class)
    static class TestConfig {
    }
}
