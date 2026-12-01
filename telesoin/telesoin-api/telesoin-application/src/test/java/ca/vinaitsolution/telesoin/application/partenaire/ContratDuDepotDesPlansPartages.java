package ca.vinaitsolution.telesoin.application.partenaire;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.AccesAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.ConsultationDuPlanPartage;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPlansPartages;
import ca.vinaitsolution.telesoin.domain.partenaire.InscriptionAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.PartenaireAuPlan;
import ca.vinaitsolution.telesoin.domain.partenaire.PlanVise;
import ca.vinaitsolution.telesoin.domain.partenaire.PorteeDeLaLecture;
import ca.vinaitsolution.telesoin.domain.partenaire.RetraitAuPlan;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port {@link DepotPlansPartages} (ADR-0178), exécuté contre chaque implémentation — en mémoire et JDBC sur
 * PostgreSQL — pour qu'elles se substituent l'une à l'autre (LSP) : ce qui s'inscrit se relit à l'identique, retraits
 * compris; un retrait ne s'inscrit qu'une fois, la seconde fois répond faux; rien ne franchit le plan, l'usager, le
 * partenaire ni l'établissement; les lectures se rangent dans l'ordre promis.
 */
public abstract class ContratDuDepotDesPlansPartages {

    /** Au millième de seconde : la précision commune aux deux implémentations. */
    private static final Instant LE = Instant.parse("2027-03-10T14:00:00.123Z").truncatedTo(ChronoUnit.MILLIS);
    private static final LocalDate JUSQU_AU = LocalDate.of(2027, 6, 30);

    protected abstract DepotPlansPartages depot();

    /** Un établissement neuf, où le dépôt n'a encore rien. */
    protected abstract IdentifiantEtablissement etablissement();

    /** Un partenaire du répertoire de cet établissement. */
    protected abstract UUID partenaire(IdentifiantEtablissement etablissement);

    /** Un usager inscrit dans cet établissement. */
    protected abstract IdentifiantUsager usager(IdentifiantEtablissement etablissement);

    private static ContexteAutorisation dans(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("essai.contrat", etablissement, Set.of(), Set.of());
    }

    private static PartenaireAuPlan nomination(IdentifiantEtablissement ici, PlanVise vise, UUID partenaire,
                                               Optional<String> personne, Instant le) {
        return new PartenaireAuPlan(UUID.randomUUID(), ici, vise,
                new PartenaireAuPlan.Engagement(partenaire, "Aide à l'hygiène", personne),
                new InscriptionAuPlan("inf.gagnon", le), Optional.empty());
    }

    private static AccesAuPlan acces(PartenaireAuPlan nomination, PorteeDeLaLecture portee, Instant le) {
        return new AccesAuPlan(UUID.randomUUID(), nomination.etablissement(), nomination.identifiant(),
                nomination.vise(), nomination.partenaire(), new AccesAuPlan.Lecture(portee, JUSQU_AU),
                new InscriptionAuPlan("inf.gagnon", le), Optional.empty());
    }

    @Test
    @DisplayName("une nomination se relit à l'identique, personne-ressource comprise, et son retrait une fois")
    void nomination() {
        IdentifiantEtablissement ici = etablissement();
        UUID partenaire = partenaire(ici);
        PlanVise vise = new PlanVise(UUID.randomUUID(), usager(ici));
        PartenaireAuPlan premiere = nomination(ici, vise, partenaire, Optional.of("eesad.julie"), LE);
        PartenaireAuPlan seconde = nomination(ici, vise, partenaire, Optional.empty(), LE.plusSeconds(60));
        PartenaireAuPlan ailleurs = nomination(ici, new PlanVise(UUID.randomUUID(), vise.usager()), partenaire,
                Optional.empty(), LE);
        depot().nommer(seconde);
        depot().nommer(premiere);
        depot().nommer(ailleurs);

        assertThat(depot().nomination(dans(ici), premiere.identifiant())).contains(premiere);
        assertThat(depot().nominationsDuPlan(dans(ici), vise.plan())).containsExactly(premiere, seconde);
        assertThat(depot().nomination(dans(etablissement()), premiere.identifiant())).isEmpty();
        assertThat(depot().nominationsDuPlan(dans(etablissement()), vise.plan())).isEmpty();

        PartenaireAuPlan retiree = premiere.retirer(new RetraitAuPlan("inf.cote", LE.plusSeconds(120), "Fin"));
        assertThat(depot().retirer(retiree)).isTrue();
        assertThat(depot().retirer(retiree)).as("une seule fois").isFalse();
        assertThat(depot().nomination(dans(ici), premiere.identifiant())).contains(retiree);
    }

    @Test
    @DisplayName("un accès se relit à l'identique, par le plan et par le partenaire, et son retrait une fois")
    void acces() {
        IdentifiantEtablissement ici = etablissement();
        UUID partenaire = partenaire(ici);
        UUID autrePartenaire = partenaire(ici);
        PlanVise vise = new PlanVise(UUID.randomUUID(), usager(ici));
        PartenaireAuPlan nommee = nomination(ici, vise, partenaire, Optional.empty(), LE);
        PartenaireAuPlan autre = nomination(ici, vise, autrePartenaire, Optional.empty(), LE);
        depot().nommer(nommee);
        depot().nommer(autre);
        AccesAuPlan premier = acces(nommee, PorteeDeLaLecture.ELEMENTS_QUI_LE_CONCERNENT, LE);
        AccesAuPlan second = acces(nommee, PorteeDeLaLecture.PLAN_COMPLET, LE.plusSeconds(60));
        AccesAuPlan duAutre = acces(autre, PorteeDeLaLecture.PLAN_COMPLET, LE);
        depot().accorder(second);
        depot().accorder(premier);
        depot().accorder(duAutre);

        assertThat(depot().acces(dans(ici), premier.identifiant())).contains(premier);
        assertThat(depot().accesDuPartenaire(dans(ici), partenaire)).containsExactly(premier, second);
        assertThat(depot().accesDuPlan(dans(ici), vise.plan())).containsExactlyInAnyOrder(premier, second, duAutre);
        assertThat(depot().acces(dans(etablissement()), premier.identifiant())).isEmpty();
        assertThat(depot().accesDuPartenaire(dans(etablissement()), partenaire)).isEmpty();

        AccesAuPlan retire = premier.retirer(new RetraitAuPlan("inf.cote", LE.plusSeconds(120), "Service terminé"));
        assertThat(depot().retirer(retire)).isTrue();
        assertThat(depot().retirer(retire)).as("une seule fois").isFalse();
        assertThat(depot().acces(dans(ici), premier.identifiant())).contains(retire);
    }

    @Test
    @DisplayName("les lectures se rangent des plus récentes aux plus anciennes, et l'usager réunit tout ce qui le nomme")
    void lecturesEtUsager() {
        IdentifiantEtablissement ici = etablissement();
        UUID partenaire = partenaire(ici);
        IdentifiantUsager louise = usager(ici);
        IdentifiantUsager marc = usager(ici);
        PlanVise vise = new PlanVise(UUID.randomUUID(), louise);
        PartenaireAuPlan nommee = nomination(ici, vise, partenaire, Optional.empty(), LE);
        PartenaireAuPlan deMarc = nomination(ici, new PlanVise(UUID.randomUUID(), marc), partenaire,
                Optional.empty(), LE);
        depot().nommer(nommee);
        depot().nommer(deMarc);
        AccesAuPlan ouvert = acces(nommee, PorteeDeLaLecture.PLAN_COMPLET, LE);
        depot().accorder(ouvert);
        ConsultationDuPlanPartage avant = new ConsultationDuPlanPartage(UUID.randomUUID(), ici, ouvert.identifiant(),
                vise, "eesad.julie", LE.plusSeconds(10), 1);
        ConsultationDuPlanPartage apres = new ConsultationDuPlanPartage(UUID.randomUUID(), ici, ouvert.identifiant(),
                vise, "eesad.julie", LE.plusSeconds(20), 2);
        depot().consigner(avant);
        depot().consigner(apres);

        assertThat(depot().consultationsDuPlan(dans(ici), vise.plan())).containsExactly(apres, avant);
        assertThat(depot().consultationsDuPlan(dans(etablissement()), vise.plan())).isEmpty();
        DepotPlansPartages.DeLUsager deLouise = depot().deLUsager(dans(ici), louise);
        assertThat(deLouise.nominations()).containsExactly(nommee);
        assertThat(deLouise.acces()).containsExactly(ouvert);
        assertThat(deLouise.consultations()).containsExactly(apres, avant);
        assertThat(depot().deLUsager(dans(ici), marc).nominations()).containsExactly(deMarc);
        assertThat(depot().deLUsager(dans(ici), marc).consultations()).isEmpty();
        assertThat(depot().deLUsager(dans(etablissement()), louise).nominations()).isEmpty();
    }
}
