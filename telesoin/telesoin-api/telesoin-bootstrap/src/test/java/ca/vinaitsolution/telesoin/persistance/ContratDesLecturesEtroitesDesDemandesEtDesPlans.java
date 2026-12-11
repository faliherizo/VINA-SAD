package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.demande.NatureDeDemande;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.planification.RattachementsDeLUsager;
import ca.vinaitsolution.telesoin.domain.servicerendu.Autorisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.AutorisationsDesServices;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat des ports de lecture étroite {@link AutorisationsDesServices} (critère 7.4, ADR-0043) et
 * {@link RattachementsDeLUsager} (critère 5.2, ADR-0040), joués sur chaque SGBD (ADR-0229) : ce qu'autorise une
 * demande selon sa nature, un plan selon l'entrée en vigueur de ses versions; une demande ou un plan cité est-il
 * celui de l'usager; rien ne franchit l'établissement. Les plans s'écrivent comme une migration : leur adaptateur
 * n'est pas celui-ci.
 */
public interface ContratDesLecturesEtroitesDesDemandesEtDesPlans extends DemandesDuContratJpa {

    LocalDate JOUR = LocalDate.of(2026, 11, 10);

    /** Le « service autorisé » de l'application démarrée. */
    AutorisationsDesServices autorisationsDesServices();

    /** Les rattachements de l'usager de l'application démarrée. */
    RattachementsDeLUsager rattachementsDeLUsager();

    private AutorisationsDesServices autorisations() {
        return sousLaPortee(AutorisationsDesServices.class, autorisationsDesServices());
    }

    private RattachementsDeLUsager rattachements() {
        return sousLaPortee(RattachementsDeLUsager.class, rattachementsDeLUsager());
    }

    private static ContexteAutorisation dans(IdentifiantEtablissement etablissement) {
        return DemandesDuContratJpa.dans(etablissement);
    }

    /** Un plan de cet usager, issu de cette demande s'il y en a une, dont la première version entre en vigueur ce jour. */
    private UUID plan(IdentifiantEtablissement ici, IdentifiantUsager usager, DemandeDeService demande,
                      LocalDate enVigueurLe) {
        UUID plan = UUID.randomUUID();
        jdbcDeLApplication().update("insert into plan_intervention (identifiant, etablissement, usager_id, "
                        + "type_valeur_id, titre, demande_service_id) values (?, ?, ?, ?, 'Plan du contrat', ?)",
                dialecte().versBase(plan), ici.code(), dialecte().versBase(usager.valeur()),
                dialecte().versBase(valeurDeReferentiel(ici, "type-de-plan", null).valeur()),
                demande == null ? null : dialecte().versBase(demande.identifiant()));
        jdbcDeLApplication().update("insert into plan_intervention_version (identifiant, plan_id, etablissement, "
                        + "usager_id, numero, en_vigueur_le, auteur, enregistree_a) values (?, ?, ?, ?, 1, ?, "
                        + "'essai.contrat', ?)", dialecte().versBase(UUID.randomUUID()), dialecte().versBase(plan),
                ici.code(), dialecte().versBase(usager.valeur()), enVigueurLe, LocalDateTime.of(2026, 11, 1, 9, 0));
        return plan;
    }

    @Test
    @DisplayName("une demande autorise le service qu'elle nomme, sauf refusée ou annulée; inconnue, rien")
    default void autorisationParLaDemande() {
        Service s = service(etablissementNeuf());
        IdentifiantEquipe equipe = new IdentifiantEquipe(UUID.randomUUID());
        DemandeDeService fermee = recue(s, Variante.de(s.reguliere(), equipe, 1).nature(NatureDeDemande.FERMEE));
        DemandeDeService refusee = recue(s, Variante.de(s.reguliere(), equipe, 1).nature(NatureDeDemande.REFUSEE));
        DemandeDeService annulee = recue(s, Variante.de(s.reguliere(), equipe, 1).nature(NatureDeDemande.ANNULEE));

        assertThat(autorisations().parLaDemande(dans(s.etablissement()), fermee.identifiant()))
                .contains(new Autorisation(true, Optional.of(s.service())));
        assertThat(autorisations().parLaDemande(dans(s.etablissement()), refusee.identifiant()))
                .contains(new Autorisation(false, Optional.of(s.service())));
        assertThat(autorisations().parLaDemande(dans(s.etablissement()), annulee.identifiant()))
                .contains(new Autorisation(false, Optional.of(s.service())));
        assertThat(autorisations().parLaDemande(dans(s.etablissement()), UUID.randomUUID())).isEmpty();
    }

    @Test
    @DisplayName("un plan autorise dès l'entrée en vigueur de sa première version, avec le service de sa demande")
    default void autorisationParLePlan() {
        Service s = service(etablissementNeuf());
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        DemandeDeService demande = recue(s, Variante.de(s.reguliere(), new IdentifiantEquipe(UUID.randomUUID()), 1));
        UUID issuDUneDemande = plan(s.etablissement(), usager, demande, JOUR);
        UUID sansDemande = plan(s.etablissement(), usager, null, JOUR);

        assertThat(autorisations().parLePlan(dans(s.etablissement()), issuDUneDemande, JOUR.minusDays(1)))
                .contains(new Autorisation(false, Optional.of(s.service())));
        assertThat(autorisations().parLePlan(dans(s.etablissement()), issuDUneDemande, JOUR))
                .contains(new Autorisation(true, Optional.of(s.service())));
        assertThat(autorisations().parLePlan(dans(s.etablissement()), sansDemande, JOUR.plusDays(3)))
                .contains(new Autorisation(true, Optional.empty()));
        assertThat(autorisations().parLePlan(dans(s.etablissement()), UUID.randomUUID(), JOUR)).isEmpty();
    }

    @Test
    @DisplayName("une demande ou un plan cité n'est rattaché qu'à son usager, dans son établissement")
    default void rattachementsALUsager() {
        Service s = service(etablissementNeuf());
        DemandeDeService demande = recue(s, Variante.de(s.reguliere(), new IdentifiantEquipe(UUID.randomUUID()), 1));
        UUID plan = plan(s.etablissement(), demande.usager(), null, JOUR);
        IdentifiantUsager autre = new IdentifiantUsager(UUID.randomUUID());

        assertThat(rattachements().demandeDe(dans(s.etablissement()), demande.identifiant(), demande.usager())).isTrue();
        assertThat(rattachements().demandeDe(dans(s.etablissement()), demande.identifiant(), autre)).isFalse();
        assertThat(rattachements().demandeDe(dans(s.etablissement()), UUID.randomUUID(), demande.usager())).isFalse();
        assertThat(rattachements().planDe(dans(s.etablissement()), plan, demande.usager())).isTrue();
        assertThat(rattachements().planDe(dans(s.etablissement()), plan, autre)).isFalse();
    }

    @Test
    @DisplayName("depuis un autre établissement, ni demande ni plan n'autorise ni n'est rattaché")
    default void rienNeFranchitLEtablissement() {
        Service s = service(etablissementNeuf());
        DemandeDeService demande = recue(s, Variante.de(s.reguliere(), new IdentifiantEquipe(UUID.randomUUID()), 1));
        UUID plan = plan(s.etablissement(), demande.usager(), demande, JOUR);
        IdentifiantEtablissement ailleurs = etablissementNeuf();

        assertThat(autorisations().parLaDemande(dans(ailleurs), demande.identifiant())).isEmpty();
        assertThat(autorisations().parLePlan(dans(ailleurs), plan, JOUR)).isEmpty();
        assertThat(rattachements().demandeDe(dans(ailleurs), demande.identifiant(), demande.usager())).isFalse();
        assertThat(rattachements().planDe(dans(ailleurs), plan, demande.usager())).isFalse();
    }
}
