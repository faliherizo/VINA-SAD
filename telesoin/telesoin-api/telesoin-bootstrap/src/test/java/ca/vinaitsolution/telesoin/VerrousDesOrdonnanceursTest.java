package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Method;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import net.javacrumbs.shedlock.spring.annotation.EnableSchedulerLock;
import net.javacrumbs.shedlock.spring.annotation.SchedulerLock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.AnnotatedBeanDefinition;
import org.springframework.beans.factory.config.BeanDefinition;
import org.springframework.context.annotation.ClassPathScanningCandidateComponentProvider;
import org.springframework.core.type.classreading.MetadataReader;

/**
 * Chaque verrou d'ordonnanceur se tient plus court au minimum qu'au maximum. ShedLock refuse sinon le verrou à
 * chaque passage, et la tâche ne s'exécute jamais, sans autre trace qu'une erreur au journal : c'était le cas de
 * l'invitation au portail et de la reprise des tracés (50 min au moins, 30 min au plus par défaut).
 */
@DisplayName("Verrous des ordonnanceurs : le minimum ne dépasse jamais le maximum")
class VerrousDesOrdonnanceursTest {

    private static final String RACINE = "ca.vinaitsolution.telesoin";

    @Test
    @DisplayName("chaque @SchedulerLock, valeurs par défaut comprises, a un minimum ≤ son maximum")
    void minimumAuPlusEgalAuMaximum() throws ClassNotFoundException {
        Duration maximumParDefaut = Duration.parse(ConfigurationHauteDisponibilite.class
                .getAnnotation(EnableSchedulerLock.class).defaultLockAtMostFor());
        List<String> fautifs = new ArrayList<>();
        List<String> verrous = new ArrayList<>();
        for (Method passage : passagesVerrouilles()) {
            SchedulerLock verrou = passage.getAnnotation(SchedulerLock.class);
            Duration minimum = duree(verrou.lockAtLeastFor(), Duration.ZERO);
            Duration maximum = duree(verrou.lockAtMostFor(), maximumParDefaut);
            verrous.add(verrou.name());
            if (minimum.compareTo(maximum) > 0) {
                fautifs.add(verrou.name() + " : " + minimum + " > " + maximum);
            }
        }

        assertThat(verrous).as("ordonnanceurs trouvés").hasSizeGreaterThanOrEqualTo(15);
        assertThat(fautifs).isEmpty();
    }

    @Test
    @DisplayName("une durée lue tient compte de la valeur par défaut d'une propriété")
    void lectureDesDurees() {
        assertThat(duree("${x:PT50M}", Duration.ZERO)).isEqualTo(Duration.ofMinutes(50));
        assertThat(duree("PT5M", Duration.ZERO)).isEqualTo(Duration.ofMinutes(5));
        assertThat(duree("", Duration.ofMinutes(30))).isEqualTo(Duration.ofMinutes(30));
    }

    private static List<Method> passagesVerrouilles() throws ClassNotFoundException {
        // Lu dans le bytecode, sans charger la classe ni évaluer ses conditions : un ordonnanceur qui n'existe que
        // si son interface est active (I-CLSC, DCI) est vérifié comme les autres.
        ClassPathScanningCandidateComponentProvider analyse = new ClassPathScanningCandidateComponentProvider(false) {
            @Override
            protected boolean isCandidateComponent(MetadataReader lecture) {
                return lecture.getAnnotationMetadata().hasAnnotatedMethods(SchedulerLock.class.getName());
            }

            @Override
            protected boolean isCandidateComponent(AnnotatedBeanDefinition definition) {
                return true;
            }
        };
        List<Method> passages = new ArrayList<>();
        for (BeanDefinition definition : analyse.findCandidateComponents(RACINE)) {
            for (Method methode : Class.forName(definition.getBeanClassName()).getDeclaredMethods()) {
                if (methode.isAnnotationPresent(SchedulerLock.class)) {
                    passages.add(methode);
                }
            }
        }
        return passages;
    }

    /** Une durée ISO, ou la valeur par défaut d'une propriété « ${clé:PT…} » — celle qui vaut sans réglage. */
    private static Duration duree(String valeur, Duration absente) {
        if (valeur.isEmpty()) {
            return absente;
        }
        String iso = valeur.startsWith("${") ? valeur.substring(valeur.indexOf(':') + 1, valeur.length() - 1) : valeur;
        return Duration.parse(iso);
    }
}
