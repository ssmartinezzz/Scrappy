package ar.scraper.config;

import io.qameta.allure.Epic;
import io.qameta.allure.Feature;
import io.qameta.allure.Story;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

import static org.assertj.core.api.Assertions.assertThat;

@Epic("Configuration")
@Feature("Dependency injection")
@Story("El grafo de beans es satisfacible")
@DisplayName("Spring wiring — todo colaborador inyectado es un bean de verdad")
class SpringWiringTest {

    private static final String PAQUETE_RAIZ = "ar.scraper";

    private static List<Class<?>> beansDeLaAplicacion() throws Exception {
        var scanner = new ClassPathScanningCandidateComponentProvider(false);
        scanner.addIncludeFilter((metadataReader, factory) -> true);

        List<Class<?>> beans = new ArrayList<>();
        for (BeanDefinition definicion : scanner.findCandidateComponents(PAQUETE_RAIZ)) {
            Class<?> clase = Class.forName(definicion.getBeanClassName());
            if (esBean(clase)) beans.add(clase);
        }
        return beans;
    }

    private static boolean esBean(Class<?> clase) {
        return AnnotatedElementUtils.hasAnnotation(clase, Component.class);
    }

    private static List<Class<?>> tiposProducidosPorBeanMethods(List<Class<?>> beans) {
        List<Class<?>> producidos = new ArrayList<>();
        for (Class<?> bean : beans) {
            if (!AnnotatedElementUtils.hasAnnotation(bean, Configuration.class)) continue;
            for (Method metodo : bean.getDeclaredMethods()) {
                if (metodo.isAnnotationPresent(Bean.class)) producidos.add(metodo.getReturnType());
            }
        }
        return producidos;
    }

    private static boolean esTipoPropio(Class<?> tipo) {
        return tipo.getName().startsWith(PAQUETE_RAIZ + ".");
    }

    private static boolean resoluble(Class<?> tipo, List<Class<?>> beans) {
        if (esBean(tipo)) return true;
        if (beans.stream().anyMatch(tipo::isAssignableFrom)) return true;
        return tiposProducidosPorBeanMethods(beans).stream().anyMatch(tipo::isAssignableFrom);
    }

    @Test
    @DisplayName("el scanner encuentra beans — si esto falla, el resto no prueba nada")
    void elScannerEncuentraBeans() throws Exception {
        assertThat(beansDeLaAplicacion())
                .as("beans encontrados bajo %s", PAQUETE_RAIZ)
                .hasSizeGreaterThan(10);
    }

    @Test
    @DisplayName("los colaboradores que llegan por ObjectProvider igual tienen que ser beans")
    void losColaboradoresOpcionalesSonBeans() throws Exception {
        assertThat(beansDeLaAplicacion())
                .as("un ObjectProvider vacío en producción es una protección apagada en silencio")
                .contains(ar.scraper.security.LoginRateLimiter.class);
    }

    @Test
    @DisplayName("un bean con varios constructores dice explícitamente cuál usar")
    void unBeanConVariosConstructoresMarcaCual() throws Exception {
        List<String> ambiguos = new ArrayList<>();

        for (Class<?> bean : beansDeLaAplicacion()) {
            Constructor<?>[] constructores = bean.getDeclaredConstructors();
            if (constructores.length < 2) continue;

            long anotados = java.util.Arrays.stream(constructores)
                    .filter(c -> c.isAnnotationPresent(Autowired.class))
                    .count();
            boolean hayVacio = java.util.Arrays.stream(constructores)
                    .anyMatch(c -> c.getParameterCount() == 0);

            if (anotados == 0 && !hayVacio) {
                ambiguos.add(String.format(
                        "%s tiene %d constructores y ninguno marcado con @Autowired",
                        bean.getSimpleName(), constructores.length));
            }
            if (anotados > 1) {
                ambiguos.add(String.format(
                        "%s marca %d constructores con @Autowired; sólo puede haber uno",
                        bean.getSimpleName(), anotados));
            }
        }

        assertThat(ambiguos)
                .as("[constructores que Spring no podría elegir]")
                .isEmpty();
    }

    @Test
    @DisplayName("ningún campo @Autowired apunta a una clase nuestra que no sea bean")
    void ningunCampoAutowiredApuntaAUnNoBean() throws Exception {
        List<Class<?>> beans = beansDeLaAplicacion();
        List<String> rotos = new ArrayList<>();

        for (Class<?> bean : beans) {
            for (Field campo : bean.getDeclaredFields()) {
                if (!campo.isAnnotationPresent(Autowired.class)) continue;
                Class<?> tipo = campo.getType();
                if (!esTipoPropio(tipo) || resoluble(tipo, beans)) continue;
                rotos.add(String.format(
                        "%s.%s es @Autowired de tipo %s, que no tiene estereotipo Spring",
                        bean.getSimpleName(), campo.getName(), tipo.getSimpleName()));
            }
        }

        assertThat(rotos)
                .as("campos @Autowired que Spring no podría resolver")
                .isEmpty();
    }

    @Test
    @DisplayName("ningún constructor de un bean pide una clase nuestra que no sea bean")
    void ningunConstructorPideUnNoBean() throws Exception {
        List<Class<?>> beans = beansDeLaAplicacion();
        List<String> rotos = new ArrayList<>();

        for (Class<?> bean : beans) {
            Constructor<?>[] constructores = bean.getDeclaredConstructors();
            if (constructores.length != 1) continue;

            for (Class<?> parametro : constructores[0].getParameterTypes()) {
                if (!esTipoPropio(parametro) || resoluble(parametro, beans)) continue;
                rotos.add(String.format(
                        "el constructor de %s pide %s, que no tiene estereotipo Spring",
                        bean.getSimpleName(), parametro.getSimpleName()));
            }
        }

        assertThat(rotos)
                .as("parámetros de constructor que Spring no podría resolver")
                .isEmpty();
    }

    @Test
    @DisplayName("ningún tipo lo producen dos métodos @Bean sin un @Primary")
    void ningunTipoTieneDosBeanMethodsSinPrimary() throws Exception {
        Map<String, List<Method>> porTipo = new TreeMap<>();
        for (Class<?> bean : beansDeLaAplicacion()) {
            if (!AnnotatedElementUtils.hasAnnotation(bean, Configuration.class) || esDeTest(bean)) continue;
            for (Method metodo : bean.getDeclaredMethods()) {
                if (!metodo.isAnnotationPresent(Bean.class)) continue;
                porTipo.computeIfAbsent(metodo.getReturnType().getName(), t -> new ArrayList<>()).add(metodo);
            }
        }

        List<String> ambiguos = porTipo.entrySet().stream()
                .filter(e -> e.getValue().size() > 1)
                .filter(e -> e.getValue().stream().noneMatch(m -> m.isAnnotationPresent(Primary.class)))
                .map(e -> e.getKey() + " <- " + e.getValue().stream()
                        .map(m -> m.getDeclaringClass().getSimpleName() + "." + m.getName()).toList())
                .toList();

        assertThat(ambiguos).as("tipos con más de un @Bean y ningún @Primary").isEmpty();
    }

    private static boolean esDeTest(Class<?> clase) {
        return clase.getProtectionDomain().getCodeSource().getLocation().getPath().contains("test-classes");
    }

    @Test
    @DisplayName("ningún parámetro de un método @Bean pide una clase nuestra que no sea bean")
    void ningunMetodoBeanPideUnNoBean() throws Exception {
        List<Class<?>> beans = beansDeLaAplicacion();
        List<String> rotos = new ArrayList<>();

        for (Class<?> bean : beans) {
            if (!AnnotatedElementUtils.hasAnnotation(bean, Configuration.class)) continue;
            for (Method metodo : bean.getDeclaredMethods()) {
                if (!metodo.isAnnotationPresent(Bean.class)) continue;
                for (Class<?> parametro : metodo.getParameterTypes()) {
                    if (!esTipoPropio(parametro) || resoluble(parametro, beans)) continue;
                    rotos.add(String.format(
                            "%s.%s pide %s, que no es un bean ni lo produce un @Bean",
                            bean.getSimpleName(), metodo.getName(), parametro.getSimpleName()));
                }
            }
        }

        assertThat(rotos)
                .as("parámetros de @Bean que Spring no podría resolver")
                .isEmpty();
    }

    @Test
    @DisplayName("un campo @Autowired que se construye solo es siempre un error")
    void ningunCampoAutowiredSeConstruyeSolo() throws Exception {
        List<String> sospechosos = new ArrayList<>();

        for (Class<?> bean : beansDeLaAplicacion()) {
            for (Field campo : bean.getDeclaredFields()) {
                if (!campo.isAnnotationPresent(Autowired.class)) continue;
                if (java.lang.reflect.Modifier.isFinal(campo.getModifiers())) {
                    sospechosos.add(String.format("%s.%s es @Autowired y final",
                            bean.getSimpleName(), campo.getName()));
                }
            }
        }

        assertThat(sospechosos)
                .as("campos @Autowired declarados final")
                .isEmpty();
    }
}
