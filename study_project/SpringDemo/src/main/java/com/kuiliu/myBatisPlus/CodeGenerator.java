package com.kuiliu.myBatisPlus;

import com.baomidou.mybatisplus.generator.AutoGenerator;
import com.baomidou.mybatisplus.generator.config.DataSourceConfig;
import com.baomidou.mybatisplus.generator.config.GlobalConfig;
import com.baomidou.mybatisplus.generator.config.OutputFile;
import com.baomidou.mybatisplus.generator.config.PackageConfig;
import com.baomidou.mybatisplus.generator.config.StrategyConfig;
import com.baomidou.mybatisplus.generator.config.rules.NamingStrategy;
import com.baomidou.mybatisplus.generator.engine.FreemarkerTemplateEngine;

import java.util.Collections;

public class CodeGenerator {

    public static void main(String[] args) {
        String projectDir = System.getProperty("user.dir");

        // 1. Database connection
        DataSourceConfig dataSourceConfig =
                new DataSourceConfig.Builder(
                        "jdbc:mysql://localhost:3306/mydb"
                                + "?characterEncoding=UTF-8",
                        "root",
                        "root"
                ).build();

        // 2. Global configuration
        GlobalConfig globalConfig = new GlobalConfig.Builder()
                .author("Jeff")
                .outputDir(projectDir + "/src/main/java")
                .build();

        // 3. Packages and XML output directory
        PackageConfig packageConfig = new PackageConfig.Builder()
                .parent("com.kuiliu.myBatisPlus")
                .entity("entity")
                .mapper("mapper")
                .service("service")
                .serviceImpl("service.impl")
                .controller("controller")
                .pathInfo(Collections.singletonMap(
                        OutputFile.xml,
                        projectDir + "/src/main/resources/mapper/myBatisPlus"
                ))
                .build();

        // 4. Tables, naming rules, and Controller style
        StrategyConfig.Builder strategyBuilder =
                new StrategyConfig.Builder();

        strategyBuilder
                .addInclude("student");

        strategyBuilder.entityBuilder()
                .naming(NamingStrategy.underline_to_camel)
                .columnNaming(NamingStrategy.underline_to_camel);

        strategyBuilder.controllerBuilder()
                .enableRestStyle();

        StrategyConfig strategyConfig = strategyBuilder.build();

        // 5. Assemble configurations and generate files
        AutoGenerator generator = new AutoGenerator(dataSourceConfig);

        generator.global(globalConfig);
        generator.packageInfo(packageConfig);
        generator.strategy(strategyConfig);

        generator.execute(new FreemarkerTemplateEngine());
    }
}
