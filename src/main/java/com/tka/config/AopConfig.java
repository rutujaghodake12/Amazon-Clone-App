package com.tka.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.EnableAspectJAutoProxy;

/** Switches on Spring AOP (@Aspect support) for the whole application. */
@Configuration
@EnableAspectJAutoProxy
public class AopConfig {
}
