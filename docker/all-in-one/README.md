# ADITO Flowable All-in-One image

This image packages the ADITO Flowable IDM and Modeler WARs on Tomcat 9 (Java 21).

```
cd docker/all-in-one
./build.sh 6.8.1.1
```

The build script builds `modules/flowable-ui/flowable-ui-idm-app` and
`modules/flowable-ui/flowable-ui-modeler-app` and copies the resulting `flowable-idm.war` and
`flowable-modeler.war` into `assets/`.

### Included Flowable apps
* Flowable IDM (`/flowable-idm`)
* Flowable Modeler (`/flowable-modeler`)

### Base image
`eclipse-temurin:21.0.13.1_2-jre-alpine-3.23`

### Tomcat
9.0.124

### Default user
user: `admin`
password: `test`
