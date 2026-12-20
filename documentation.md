---
layout: documentation
---

# Eclipse GlassFish Guides

## Current Release - 8.0.5 {#current}

### Common GlassFish guides (for GlassFish variants)

* [Application Development Guide](docs/latest/application-development-guide.html)
  ([pdf](docs/latest/application-development-guide.pdf))
* [Error Messages Reference](docs/latest/error-messages-reference.html)
  ([pdf](docs/latest/error-messages-reference.pdf))
* [Performance Tuning Guide](docs/latest/performance-tuning-guide.html)
  ([pdf](docs/latest/performance-tuning-guide.pdf))
* [Reference Manual](docs/latest/reference-manual.html)
  ([pdf](docs/latest/reference-manual.pdf))
* [Release Notes](docs/latest/release-notes.html)
  ([pdf](docs/latest/release-notes.pdf))

### GlassFish Server guides

* [Add On Component Development Guide](docs/latest/add-on-component-development-guide.html)
  ([pdf](docs/latest/add-on-component-development-guide.pdf))
* [Administration Guide](docs/latest/administration-guide.html)
  ([pdf](docs/latest/administration-guide.pdf))
* [Application Deployment Guide](docs/latest/application-deployment-guide.html)
  ([pdf](docs/latest/application-deployment-guide.pdf))
* [Deployment Planning Guide](docs/latest/deployment-planning-guide.html)
  ([pdf](docs/latest/deployment-planning-guide.pdf))
* [High Availability Administration Guide](docs/latest/ha-administration-guide.html)
  ([pdf](docs/latest/ha-administration-guide.pdf))
* [Installation Guide](docs/latest/installation-guide.html)
  ([pdf](docs/latest/installation-guide.pdf))
* [Server Quick Start Guide](docs/latest/quick-start-guide.html)
  ([pdf](docs/latest/quick-start-guide.pdf))
* [Server Security Guide](docs/latest/security-guide.html)
  ([pdf](docs/latest/security-guide.pdf))
* [Server Troubleshooting Guide](docs/latest/troubleshooting-guide.html)
  ([pdf](docs/latest/troubleshooting-guide.pdf))
* [Upgrade Guide](docs/latest/upgrade-guide.html)
  ([pdf](docs/latest/upgrade-guide.pdf))

### Embedded GlassFish guides

* [Embedded Server Guide](docs/latest/embedded-server-guide.html)
  ([pdf](docs/latest/embedded-server-guide.pdf))

### Guides for other GlassFish versions {#older}

* [Development version (8.0.6-SNAPSHOT)](docs#development)
* [7.1.1 release](docs#7.1.1)
* [7.0.26 release](docs#7.0.26)
* [All other versions](docs)

## Documentation for GlassFish Docker images {#docker}

The documentation for the official Docker images is here:

* [Eclipse GlassFish Docker Images](https://github.com/eclipse-ee4j/glassfish.docker/wiki)

## IDE plugins {#ide-plugins}

Using GlassFish in all major IDEs is documented at the OmniFish developer pages:

* [GlassFish in IntelliJ Idea](https://omnifish.ee/developers/glassfish-server/ide-plugins-for-glassfish/intellij-idea/)
* [GlassFish in Visual Studio Code](https://omnifish.ee/developers/glassfish-server/ide-plugins-for-glassfish/eclipse-glassfish-in-visual-studio-code/)
* [GlassFish in Eclipse IDE](https://omnifish.ee/developers/glassfish-server/ide-plugins-for-glassfish/eclipse-ide/)
* [GlassFish in Netbeans](https://omnifish.ee/developers/glassfish-server/ide-plugins-for-glassfish/netbeans/)

## Maven Plugins {#maven-plugins}

Maven plugins for GlassFish:

* [Embedded GlassFish Maven Plugin](https://github.com/eclipse-ee4j/glassfish-maven-embedded-plugin) - A Maven plugin for managing Embedded GlassFish server instances during the build lifecycle, useful for integration testing and running applications directly from Maven.

## Arquillian Containers {#arquillian-containers}

Information about using GlassFish with Arquillian for integration testing:

* [GlassFish Arquillian Containers by OmniFish](https://omnifish.ee/developers/glassfish-server/arquillian-containers/)

NOTE: There are no official Arquillian containers by the GlassFish project and the containers provided by the Arquillian project are obsolete and unmaintained. OmniFish provides up-to-date containers for GlassFish.

## Jakarta EE Documentation {#jakarta-ee}

GlassFish, Jakarta EE Platform, and GlassFish Embedded, Jakarta EE Platform, provide the following Jakarta EE APIs:

* [Jakarta EE Platform 10 APIs](https://jakarta.ee/specifications/platform/10/)
* [Jakarta MVC 2.1](https://jakarta.ee/specifications/mvc/2.1/)

GlassFish, Jakarta EE Web Profile, and GlassFish Embedded, Jakarta EE Web Profile, provide the following Jakarta EE APIs:

* [Jakarta EE Web Profile 10 APIs](https://jakarta.ee/specifications/webprofile/10/)
* [Jakarta MVC 2.1](https://jakarta.ee/specifications/mvc/2.1/)

### More Jakarta EE resources {#more-jakarta-ee}

* [Jakarta EE Documentation](https://jakarta.ee/resources/#documentation)

## MicroProfile Documentation {#microprofile}

All variants of GlassFish 8.0.5 provide the following [MicroProfile 6.1](https://microprofile.io/compatible/6-1/) APIs (since GlassFish 7.1.0):

* [MicroProfile Config 3.1.3](https://github.com/eclipse/microprofile-config/releases/tag/3.1.3)
* [MicroProfile JWT RBAC 2.2.1](https://github.com/eclipse/microprofile-jwt-auth/releases/tag/2.2.1)
* [MicroProfile Rest Client 4.0](https://github.com/eclipse/microprofile-rest-client/releases/tag/4.0)

The above MicroProfile APIs are supported by all the following GlassFish variants:

* GlassFish 8.0.5, Jakarta EE Platform
* GlassFish 8.0.5, Jakarta EE Web Profile
* GlassFish Embedded 8.0.5, Jakarta EE Platform
* GlassFish Embedded 8.0.5, Jakarta EE Web Profile


## Eclipse Open MQ Documentation {#open-mq}

* See the [Open MQ Project](https://eclipse-ee4j.github.io/openmq/guides)
