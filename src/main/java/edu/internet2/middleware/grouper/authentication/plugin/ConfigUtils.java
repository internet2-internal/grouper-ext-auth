package edu.internet2.middleware.grouper.authentication.plugin;

import edu.internet2.middleware.grouperClient.config.ConfigPropertiesCascadeBase;
import org.apache.commons.lang3.StringUtils;
import org.osgi.framework.BundleContext;
import org.osgi.framework.FrameworkUtil;
import org.osgi.framework.InvalidSyntaxException;
import org.osgi.framework.ServiceReference;
import org.pac4j.core.client.config.BaseClientConfiguration;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.core.io.ResourceLoader;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.time.Period;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

public class ConfigUtils {
    final static ResourceLoader resourceLoader = new DefaultResourceLoader();

    final static BundleContext bundleContext = FrameworkUtil.getBundle(GrouperAuthentication.class).getBundleContext();

    public static ConfigPropertiesCascadeBase getBestGrouperConfiguration() {
        if (isGrouperUi()) {
            return getConfigPropertiesCascadeBase("ui");
        } else if (isGrouperWs()) {
            return getConfigPropertiesCascadeBase("ws");
        } else if (isGrouperDaemon()) {
            return getConfigPropertiesCascadeBase("daemon");
        } else {
            throw new RuntimeException("no appropriate configuration found");
        }
    }

    public static ConfigPropertiesCascadeBase getConfigPropertiesCascadeBase(String type) {
        try {
            ServiceReference<ConfigPropertiesCascadeBase> serviceReference = (ServiceReference<ConfigPropertiesCascadeBase>) bundleContext.getServiceReferences(ConfigPropertiesCascadeBase.class, "(type=" + type + ")").toArray()[0];
            return bundleContext.getService(serviceReference);
        } catch (InvalidSyntaxException e) {
            throw new RuntimeException(e);
        }
    }

    public static void setProperties(BaseClientConfiguration configuration, String authMechanism) {
        ConfigPropertiesCascadeBase grouperConfig = getBestGrouperConfiguration();

        Class<?> clazz = configuration.getClass();
        for (String name : grouperConfig.propertyNames()) {
            if (name.startsWith("external.authentication." + authMechanism)) {
                String fieldName = name.substring(name.lastIndexOf('.') + 1);
                try {
                    Method method = getSetter(clazz, getMethodNameFromFieldName(fieldName));
                    method.invoke(configuration, getProperty(grouperConfig, method.getParameterTypes()[0], name));
                } catch (NoSuchMethodException | IllegalAccessException | InvocationTargetException |
                         ClassNotFoundException e) {
                    try {
                        Field field = getField(clazz, fieldName);
                        field.setAccessible(true);
                        field.set(configuration, getProperty(grouperConfig, field.getType(), name));
                    } catch (NoSuchFieldException | IllegalAccessException | ClassNotFoundException ex) {
                        throw new RuntimeException("could not set " + fieldName, ex);
                    }
                }
            }
        }
    }

    private static String getMethodNameFromFieldName(String fieldName) {
        return "set" + StringUtils.capitalize(fieldName);
    }

    private static Field getField(Class clazz, String name) throws NoSuchFieldException {
        try {
            return clazz.getDeclaredField(name);
        } catch (NoSuchFieldException e) {
            if (clazz.equals(Object.class)) {
                throw new NoSuchFieldException(name);
            }
            return getField(clazz.getSuperclass(), name);
        }
    }

    private static Method getSetter(Class clazz, String name) throws NoSuchMethodException {
        //TODO: this is dangerous. currently there are no overloaded methods, but there could be in the future. need to decide best way to handle this (parameter type precedence?)
        return Arrays.stream(clazz.getMethods()).filter(m -> m.getName().equals(name)).findFirst().orElseThrow(NoSuchMethodException::new);
    }

    private static Object getProperty(ConfigPropertiesCascadeBase configPropertiesCascadeBase, Type type, String propName) throws ClassNotFoundException {
        if (Enum.class.isAssignableFrom((Class<?>) type)) {
            return Enum.valueOf((Class<Enum>)type, configPropertiesCascadeBase.propertyValueString(propName));
        } else {
            switch (type.getTypeName()) {
                case "java.lang.String": {
                    return configPropertiesCascadeBase.propertyValueString(propName);
                }
                case "int":
                case "java.lang.Integer": {
                    return configPropertiesCascadeBase.propertyValueInt(propName);
                }
                case "long":
                case "java.lang.Long": {
                    return Long.parseLong(configPropertiesCascadeBase.propertyValueString(propName));
                }
                case "double":
                case "java.lang.Double": {
                    return Double.parseDouble(configPropertiesCascadeBase.propertyValueString(propName));
                }
                case "boolean":
                case "java.lang.Boolean": {
                    return configPropertiesCascadeBase.propertyValueBoolean(propName);
                }
                case "java.util.List":
                case "java.util.Collection": {
                    return Arrays.asList(configPropertiesCascadeBase.propertyValueString(propName).split(","));
                }
                case "java.util.Set": {
                    Set set = new HashSet();
                    for (String prop : configPropertiesCascadeBase.propertyValueString(propName).split(",")) {
                        set.add(prop);
                    }
                    return set;
                }
                case "java.util.Map": {
                    Map<String, String> map = new HashMap();
                    for (String pairs : configPropertiesCascadeBase.propertyValueString(propName).split(",")) {
                        String[] keyValue = pairs.split("=");
                        map.put(keyValue[0].trim(), keyValue[1].trim());
                    }
                    return map;
                }
                case "java.time.Period": {
                    return Period.parse(configPropertiesCascadeBase.propertyValueString(propName));
                }
                case "org.springframework.core.io.WritableResource":
                case "org.springframework.core.io.Resource": {
                    return resourceLoader.getResource(configPropertiesCascadeBase.propertyValueString(propName));
                }
                default:
                    throw new IllegalStateException("Unexpected type: " + type.getTypeName());
            }
        }
    }

    public static boolean isGrouperUi() {
        return getConfigPropertiesCascadeBase("hibernate").propertyValueBoolean("grouper.is.ui", false);
    }

    public static boolean isGrouperWs() {
        return getConfigPropertiesCascadeBase("hibernate").propertyValueBoolean("grouper.is.ws", false);
    }

    public static boolean isGrouperDaemon() {
        return getConfigPropertiesCascadeBase("hibernate").propertyValueBoolean("grouper.is.daemon", false);
    }
}
