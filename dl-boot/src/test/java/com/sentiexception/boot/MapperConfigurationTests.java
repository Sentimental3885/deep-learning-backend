package com.sentiexception.boot;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;

import java.lang.reflect.Modifier;
import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:mysql://127.0.0.1:1/deep_learning_test",
        "dl.auth.jwt-secret=MDEyMzQ1Njc4OTAxMjM0NTY3ODkwMTIzNDU2Nzg5MDE="
})
class MapperConfigurationTests {
    @Autowired private ApplicationContext context;
    @Autowired private SqlSessionFactory factory;

    @Test
    void everyBusinessMapperIsRegisteredAndItsCustomMethodsComeFromXml() throws Exception {
        var config = assertInstanceOf(MybatisConfiguration.class, factory.getConfiguration());
        var resources = new PathMatchingResourcePatternResolver()
                .getResources("classpath*:com/sentiexception/*/mapper/*Mapper.class");
        assertTrue(resources.length > 0);
        var seen = new HashSet<String>();
        for (var resource : resources) {
            var url = resource.getURL().toString();
            String name = url.substring(url.lastIndexOf("com/sentiexception/"), url.length() - 6).replace('/', '.');
            var type = Class.forName(name);
            assertTrue(type.isInterface() && type.isAnnotationPresent(Mapper.class), name);
            assertTrue(seen.add(name), name);
            assertTrue(config.hasMapper(type), name);
            assertNotNull(context.getBean(type));
            if (BaseMapper.class.isAssignableFrom(type)) {
                assertTrue(config.hasStatement(name + ".insert"), name);
            }
            for (var method : type.getDeclaredMethods()) {
                if (!Modifier.isAbstract(method.getModifiers())) {
                    continue;
                }
                var id = name + "." + method.getName();
                assertTrue(config.hasStatement(id), id);
                var source = config.getMappedStatement(id).getResource();
                assertTrue(source.contains(type.getSimpleName() + ".xml"), id + " from " + source);
            }
        }
    }
}
