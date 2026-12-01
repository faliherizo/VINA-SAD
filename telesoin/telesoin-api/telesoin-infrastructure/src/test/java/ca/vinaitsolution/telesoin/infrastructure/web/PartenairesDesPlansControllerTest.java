package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import ca.vinaitsolution.telesoin.application.partenaire.LireLesPlansPartages;
import ca.vinaitsolution.telesoin.application.partenaire.PartagerLesPlans;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.CommandeAcces;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.CommandeNomination;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.VuePartenairesDuPlan;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.VuePlanAuPortail;
import ca.vinaitsolution.telesoin.application.partenaire.VuesDesPlansPartages.VuePlanPartage;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.lang.reflect.Method;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Le point d'entrée des partenaires des plans transmet chaque geste pour l'usager et le plan du chemin, et le portail
 * n'y a que des lectures (addenda 1, Q18; ADR-0178).
 */
@DisplayName("Point d'entrée des partenaires des plans (addenda 1, Q18; ADR-0178)")
class PartenairesDesPlansControllerTest {

    private final PartagerLesPlans partager = mock(PartagerLesPlans.class);
    private final LireLesPlansPartages lire = mock(LireLesPlansPartages.class);
    private final FournisseurContexte fournisseur = mock(FournisseurContexte.class);
    private final HttpServletRequest requete = mock(HttpServletRequest.class);
    private final ContexteAutorisation contexte = new ContexteAutorisation("inf.tremblay",
            IdentifiantEtablissement.capitaleNationale(), Set.of(), Set.of());
    private final PartenairesDesPlansController controleur = new PartenairesDesPlansController(partager, lire,
            fournisseur);

    @Test
    @DisplayName("lire, nommer, retirer, ouvrir et fermer l'accès, pour l'usager et le plan du chemin")
    void gestesDeLEtablissement() {
        UUID usager = UUID.randomUUID();
        UUID partenaire = UUID.randomUUID();
        IdentifiantUsager identifiant = new IdentifiantUsager(usager);
        LocalDate fin = LocalDate.of(2027, 6, 30);
        VuePartenairesDuPlan vue = new VuePartenairesDuPlan(null, List.of(), List.of(), List.of(), 365);
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(partager.duPlan(contexte, identifiant, "plan")).thenReturn(vue);
        when(partager.nommer(contexte, identifiant, "plan", new CommandeNomination(partenaire.toString(), "Rôle",
                "eesad.julie"))).thenReturn(vue);
        when(partager.retirerLaNomination(contexte, identifiant, "plan", "nomination", "Fin")).thenReturn(vue);
        when(partager.accorder(contexte, identifiant, "plan", "nomination", new CommandeAcces("PLAN_COMPLET", fin)))
                .thenReturn(vue);
        when(partager.retirerLAcces(contexte, identifiant, "plan", "acces", "Fin")).thenReturn(vue);

        assertThat(controleur.duPlan(requete, usager, "plan")).isSameAs(vue);
        assertThat(controleur.nommer(requete, usager, "plan", new PartenairesDesPlansController.DemandeNomination(
                partenaire, "Rôle", "eesad.julie"))).isSameAs(vue);
        assertThat(controleur.retirerLaNomination(requete, usager, "plan", "nomination",
                new PartenairesDesPlansController.DemandeRetrait("Fin"))).isSameAs(vue);
        assertThat(controleur.accorder(requete, usager, "plan", "nomination",
                new PartenairesDesPlansController.DemandeAcces("PLAN_COMPLET", fin))).isSameAs(vue);
        assertThat(controleur.retirerLAcces(requete, usager, "plan", "acces",
                new PartenairesDesPlansController.DemandeRetrait("Fin"))).isSameAs(vue);
    }

    @Test
    @DisplayName("au portail, la liste et la lecture d'un plan partagé")
    void portail() {
        VuePlanPartage lu = new VuePlanPartage(null, 2, LocalDate.of(2027, 3, 1), List.of(), false);
        List<VuePlanAuPortail> liste = List.of();
        when(fournisseur.depuis(requete)).thenReturn(contexte);
        when(lire.auPortail(contexte)).thenReturn(liste);
        when(lire.lire(contexte, "acces")).thenReturn(lu);

        assertThat(controleur.auPortail(requete)).isSameAs(liste);
        assertThat(controleur.lire(requete, "acces")).isSameAs(lu);
    }

    @Test
    @DisplayName("le portail n'a ici que des lectures : aucune adresse du portail n'écrit un plan")
    void portailEnLectureSeule() {
        List<Method> duPortail = Arrays.stream(PartenairesDesPlansController.class.getDeclaredMethods())
                .filter(methode -> Arrays.stream(methode.getAnnotations()).anyMatch(annotation -> adresses(annotation)
                        .stream().anyMatch(adresse -> adresse.startsWith("/api/portail-partenaire"))))
                .toList();

        assertThat(duPortail).extracting(Method::getName).containsExactlyInAnyOrder("auPortail", "lire");
        assertThat(duPortail).allSatisfy(methode -> assertThat(methode.isAnnotationPresent(GetMapping.class))
                .as(methode.getName()).isTrue());
    }

    private static List<String> adresses(java.lang.annotation.Annotation annotation) {
        try {
            Method valeur = annotation.annotationType().getMethod("value");
            return Arrays.asList((String[]) valeur.invoke(annotation));
        } catch (ReflectiveOperationException | ClassCastException sansAdresse) {
            return List.of();
        }
    }
}
