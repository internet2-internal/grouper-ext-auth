FROM amazoncorretto:17 as install

ARG TOMCAT_VERSION=10.1.15

COPY keys/* /tmp/keys/

RUN yum install -y tar gzip

RUN gpg --import /tmp/keys/TOMCAT_PGP_KEYS

RUN curl -L https://archive.apache.org/dist/tomcat/tomcat-10/v$TOMCAT_VERSION/bin/apache-tomcat-$TOMCAT_VERSION.tar.gz -o apache-tomcat-$TOMCAT_VERSION.tar.gz \
    && curl https://archive.apache.org/dist/tomcat/tomcat-10/v$TOMCAT_VERSION/bin/apache-tomcat-$TOMCAT_VERSION.tar.gz.asc -o apache-tomcat-$TOMCAT_VERSION.tar.gz.asc \
    && gpg --verify apache-tomcat-$TOMCAT_VERSION.tar.gz.asc apache-tomcat-$TOMCAT_VERSION.tar.gz \
    && tar -zxvf apache-tomcat-$TOMCAT_VERSION.tar.gz -C /opt \
    && rm apache-tomcat-$TOMCAT_VERSION.tar.gz \
    && mv /opt/apache-tomcat-$TOMCAT_VERSION/ /opt/tomcat \
    && rm -rf /opt/tomcat/webapps/*

FROM amazoncorretto:17 as shib-setup

RUN yum install -y dos2unix

COPY opt-shibboleth-idp /opt/shibboleth-idp/

RUN dos2unix /opt/shibboleth-idp/bin/*.sh \
    && chmod +x /opt/shibboleth-idp/bin/*.sh

FROM amazoncorretto:17 as prod

COPY --from=install /opt/tomcat /opt/tomcat/

COPY --from=shib-setup /opt/shibboleth-idp /opt/shibboleth-idp/

COPY tomcat/idp.xml /opt/tomcat/conf/Catalina/localhost/
COPY tomcat/server.xml /opt/tomcat/conf/
COPY tomcat/setenv.sh /opt/tomcat/bin/

ENTRYPOINT /opt/shibboleth-idp/bin/build.sh && /opt/tomcat/bin/catalina.sh run

FROM prod as dev

FROM prod