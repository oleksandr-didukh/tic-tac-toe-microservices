package com.tictactoe.gamesession.config;

import org.flywaydb.core.Flyway;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.beans.factory.config.BeanFactoryPostProcessor;
import org.springframework.beans.factory.config.ConfigurableListableBeanFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.env.Environment;

import javax.sql.DataSource;
import java.util.Arrays;
import java.util.stream.Stream;

@Configuration
public class FlywayMigrationConfig {

    private static final String FLYWAY_BEAN_NAME = "flyway";
    private static final String ENTITY_MANAGER_FACTORY_BEAN_NAME = "entityManagerFactory";
    private static final String DEFAULT_LOCATION = "classpath:db/migration";

    @Bean(name = FLYWAY_BEAN_NAME, initMethod = "migrate")
    @ConditionalOnMissingBean(Flyway.class)
    @ConditionalOnProperty(prefix = "spring.flyway", name = "enabled", havingValue = "true", matchIfMissing = true)
    public Flyway flyway(DataSource dataSource, Environment environment) {
        String[] locations = environment.getProperty("spring.flyway.locations", String[].class, new String[]{DEFAULT_LOCATION});
        boolean baselineOnMigrate = environment.getProperty("spring.flyway.baseline-on-migrate", Boolean.class, false);
        String baselineVersion = environment.getProperty("spring.flyway.baseline-version");
        String table = environment.getProperty("spring.flyway.table");

        var configuration = Flyway.configure()
                .dataSource(dataSource)
                .locations(locations)
                .baselineOnMigrate(baselineOnMigrate);

        if (baselineVersion != null && !baselineVersion.isBlank()) {
            configuration.baselineVersion(baselineVersion);
        }
        if (table != null && !table.isBlank()) {
            configuration.table(table);
        }

        return configuration.load();
    }

    @Bean
    public static BeanFactoryPostProcessor entityManagerFactoryDependsOnFlyway() {
        return new FlywayDependsOnEntityManagerFactoryPostProcessor();
    }

    private static final class FlywayDependsOnEntityManagerFactoryPostProcessor implements BeanFactoryPostProcessor {

        @Override
        public void postProcessBeanFactory(ConfigurableListableBeanFactory beanFactory) throws BeansException {
            if (!beanFactory.containsBeanDefinition(ENTITY_MANAGER_FACTORY_BEAN_NAME)
                    || !beanFactory.containsBeanDefinition(FLYWAY_BEAN_NAME)) {
                return;
            }

            BeanDefinition beanDefinition = beanFactory.getBeanDefinition(ENTITY_MANAGER_FACTORY_BEAN_NAME);
            String[] dependsOn = beanDefinition.getDependsOn();
            if (dependsOn == null) {
                beanDefinition.setDependsOn(FLYWAY_BEAN_NAME);
                return;
            }
            if (Arrays.asList(dependsOn).contains(FLYWAY_BEAN_NAME)) {
                return;
            }
            beanDefinition.setDependsOn(Stream.concat(Arrays.stream(dependsOn), Stream.of(FLYWAY_BEAN_NAME))
                    .toArray(String[]::new));
        }
    }
}
