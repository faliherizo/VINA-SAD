package ca.vinaitsolution.telesoin.persistance;

import java.util.Map;
import java.util.WeakHashMap;
import org.springframework.context.ApplicationContext;
import org.springframework.core.Ordered;
import org.springframework.test.annotation.DirtiesContext.HierarchyMode;
import org.springframework.test.context.TestContext;
import org.springframework.test.context.support.AbstractTestExecutionListener;

/**
 * Périme un contexte Spring branché sur un conteneur SQL Server qui n'est plus celui en service.
 *
 * <p>Le cache des contextes de Spring garde l'application démarrée par une classe d'essais pour les suivantes. Si le
 * conteneur a été recréé entre-temps ({@link SurSqlServerReel#source()} : abattu faute de mémoire, ou arrêté exprès par
 * {@code RepriseDuConteneurSqlServerTest}), ce contexte vise encore l'ancien port, et chaque essai attendrait trente
 * secondes un serveur absent. Avant chaque classe, le contexte est comparé au rang du conteneur qu'il a connu; s'il
 * diffère, il est marqué périmé et Spring en démarre un neuf, sur le conteneur en service.
 */
public class ContexteDuConteneurEnService extends AbstractTestExecutionListener {

    /* Les contextes sont des clés faibles : un contexte fermé et retiré du cache n'est pas retenu ici. */
    private static final Map<ApplicationContext, Integer> RANG_CONNU = new WeakHashMap<>();

    /* Avant DirtiesContextBeforeModesTestExecutionListener (1500) et l'injection des dépendances (2000). */
    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE + 100;
    }

    @Override
    public void beforeTestClass(TestContext contexte) {
        if (!SurSqlServerReel.class.isAssignableFrom(contexte.getTestClass()) || !contexte.hasApplicationContext()) {
            return;
        }
        int enService = SurSqlServerReel.generationEnService();
        synchronized (RANG_CONNU) {
            ApplicationContext application = contexte.getApplicationContext();
            Integer connu = RANG_CONNU.putIfAbsent(application, enService);
            if (connu != null && connu != enService) {
                RANG_CONNU.remove(application);
                contexte.markApplicationContextDirty(HierarchyMode.EXHAUSTIVE);
            }
        }
    }

    @Override
    public void prepareTestInstance(TestContext contexte) {
        if (SurSqlServerReel.class.isAssignableFrom(contexte.getTestClass())) {
            synchronized (RANG_CONNU) {
                RANG_CONNU.putIfAbsent(contexte.getApplicationContext(), SurSqlServerReel.generationEnService());
            }
        }
    }
}
