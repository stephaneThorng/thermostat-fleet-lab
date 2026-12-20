package com.lab.fleet.adapter.out.gateway;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(DeviceGatewayProperties.class)
class DeviceGatewayConfiguration {}
