package ca.vinaitsolution.telesoin.persistance;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.servicerendu.AppelDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ConstatDePosition;
import ca.vinaitsolution.telesoin.domain.servicerendu.ConstatDuService;
import ca.vinaitsolution.telesoin.domain.servicerendu.DecisionSurCorrection;
import ca.vinaitsolution.telesoin.domain.servicerendu.DepotServicesRendus;
import ca.vinaitsolution.telesoin.domain.servicerendu.Justification;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.NatureDeRealisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.PositionALaConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.PreuveDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.QualiteDuSignataire;
import ca.vinaitsolution.telesoin.domain.servicerendu.Realisation;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReglesDePosition;
import ca.vinaitsolution.telesoin.domain.servicerendu.SceauDeLaPreuve;
import ca.vinaitsolution.telesoin.domain.servicerendu.ServiceRendu;
import ca.vinaitsolution.telesoin.domain.servicerendu.Signature;
import ca.vinaitsolution.telesoin.domain.servicerendu.SignatureDeLUsager;
import ca.vinaitsolution.telesoin.domain.servicerendu.Statut;
import ca.vinaitsolution.telesoin.domain.servicerendu.TraceManuscrite;
import ca.vinaitsolution.telesoin.domain.servicerendu.VersionDuServiceRendu;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Contrat du port {@link DepotServicesRendus} (critères 7.1 à 7.6; ADR-0043, ADR-0103, ADR-0229), joué sur chaque
 * SGBD : un service rendu se relit tel que confirmé, tâches et preuve comprises, quel que soit son mécanisme; une
 * correction attend sa décision, puis n'attend plus; il se lit par identifiant, par occurrence et par usager; rien ne
 * franchit l'établissement.
 */
public interface ContratDuDepotDesServicesRendus extends BaseDuContratJpa {

    Instant DEBUT = Instant.parse("2026-11-03T14:00:00Z");

    /** Le dépôt de l'application démarrée. */
    DepotServicesRendus depotDesServicesRendus();

    private DepotServicesRendus depot() {
        return sousLaPortee(DepotServicesRendus.class, depotDesServicesRendus());
    }

    private static ContexteAutorisation dans(IdentifiantEtablissement etablissement) {
        return new ContexteAutorisation("essai.contrat", etablissement, Set.of(), Set.of());
    }

    /** Les valeurs de référentiel d'un établissement qu'un service rendu nomme. */
    record Referentiels(IdentifiantEtablissement etablissement, IdentifiantValeur statutRealise,
                        IdentifiantValeur statutNonRealise, IdentifiantValeur service, IdentifiantValeur motif,
                        IdentifiantValeur pansement, IdentifiantValeur injection) {
    }

    private Referentiels referentiels(IdentifiantEtablissement ici) {
        return new Referentiels(ici, valeurDeReferentiel(ici, "statut-de-realisation", null),
                valeurDeReferentiel(ici, "statut-de-realisation", null), valeurDeReferentiel(ici, "service-offert", null),
                valeurDeReferentiel(ici, "motif-de-non-realisation", null),
                valeurDeReferentiel(ici, "tache-realisee", null), valeurDeReferentiel(ici, "tache-realisee", null));
    }

    private static ConstatDuService realise(Referentiels r, Set<IdentifiantValeur> taches) {
        return new ConstatDuService(new Statut(r.statutRealise(), NatureDeRealisation.REALISE), r.service(),
                Optional.of(new Realisation(new Intervalle(DEBUT, DEBUT.plusSeconds(3_600)), Duration.ofMinutes(45),
                        "Domicile", taches)), Optional.empty());
    }

    private static ServiceRendu confirme(Referentiels r, Optional<IdentifiantUsager> usager, ModeDeConfirmation mode,
                                         PreuveDeConfirmation preuve) {
        ServiceRendu.Entete entete = new ServiceRendu.Entete(UUID.randomUUID(), r.etablissement(), UUID.randomUUID(),
                UUID.randomUUID(), new IdentifiantEquipe(UUID.randomUUID()), usager);
        Signature signature = new Signature("inf.roy", DEBUT.plusSeconds(4_000), mode, Optional.empty(),
                Optional.ofNullable(preuve));
        return ServiceRendu.confirmer(entete, new VersionDuServiceRendu(UUID.randomUUID(), 1,
                realise(r, Set.of(r.pansement(), r.injection())), signature, Optional.empty()));
    }

    private static void assertMemeService(ServiceRendu lu, ServiceRendu attendu) {
        assertThat(lu.entete()).isEqualTo(attendu.entete());
        assertThat(lu.versions()).containsExactlyElementsOf(attendu.versions());
        assertThat(lu.decisions()).containsExactlyInAnyOrderElementsOf(attendu.decisions());
    }

    @Test
    @DisplayName("un service se relit tel que confirmé; sa correction attend sa décision, puis n'attend plus")
    default void confirmationCorrectionDecision() {
        Referentiels r = referentiels(etablissementNeuf());
        ServiceRendu service = confirme(r, Optional.of(new IdentifiantUsager(UUID.randomUUID())),
                ModeDeConfirmation.APPEL_DE_CONFIRMATION, new AppelDeConfirmation(DEBUT.plusSeconds(3_800), true,
                        Optional.of("Usager"), "Service confirmé"));
        depot().confirmer(service);
        VersionDuServiceRendu correction = service.proposer(UUID.randomUUID(), new ConstatDuService(
                new Statut(r.statutNonRealise(), NatureDeRealisation.NON_REALISE), r.service(), Optional.empty(),
                Optional.of(new Justification(r.motif(), Optional.of("Absent")))),
                new Signature("inf.roy", DEBUT.plusSeconds(9_000), ModeDeConfirmation.PAR_L_INTERVENANT,
                        Optional.empty()), "Usager absent en fait");
        depot().ajouter(service, correction);

        assertMemeService(depot().parIdentifiant(dans(r.etablissement()), service.identifiant()).orElseThrow(), service);
        assertThat(depot().aCorrectionEnAttente(dans(r.etablissement()))).extracting(ServiceRendu::identifiant)
                .containsExactly(service.identifiant());

        DecisionSurCorrection decision = service.decider(UUID.randomUUID(), 2, false, "pilote.essai",
                DEBUT.plusSeconds(10_000), "Pas de pièce");
        depot().ajouter(service, decision);

        assertThat(depot().aCorrectionEnAttente(dans(r.etablissement()))).isEmpty();
        assertMemeService(depot().parIdentifiant(dans(r.etablissement()), service.identifiant()).orElseThrow(), service);
    }

    @Test
    @DisplayName("US-623 (Q19) : le mode de réalisation se relit tel que confirmé, et sa correction aussi")
    default void modeDeRealisation() {
        Referentiels r = referentiels(etablissementNeuf());
        IdentifiantValeur visio = valeurDeReferentiel(r.etablissement(), "mode-de-realisation", null);
        IdentifiantValeur telephone = valeurDeReferentiel(r.etablissement(), "mode-de-realisation", null);
        ServiceRendu.Entete entete = new ServiceRendu.Entete(UUID.randomUUID(), r.etablissement(), UUID.randomUUID(),
                UUID.randomUUID(), new IdentifiantEquipe(UUID.randomUUID()), Optional.empty());
        ServiceRendu service = ServiceRendu.confirmer(entete, new VersionDuServiceRendu(UUID.randomUUID(), 1,
                realiseEn(r, visio), new Signature("inf.roy", DEBUT.plusSeconds(4_000),
                ModeDeConfirmation.PAR_L_INTERVENANT, Optional.empty()), Optional.empty()));
        depot().confirmer(service);
        VersionDuServiceRendu correction = service.proposer(UUID.randomUUID(), realiseEn(r, telephone),
                new Signature("inf.roy", DEBUT.plusSeconds(9_000), ModeDeConfirmation.PAR_L_INTERVENANT,
                        Optional.empty()), "Fait par téléphone");
        depot().ajouter(service, correction);

        ServiceRendu lu = depot().parIdentifiant(dans(r.etablissement()), service.identifiant()).orElseThrow();
        assertMemeService(lu, service);
        assertThat(lu.versions()).extracting(version -> version.constat().realisation().orElseThrow().mode())
                .containsExactly(Optional.of(visio), Optional.of(telephone));
    }

    private static ConstatDuService realiseEn(Referentiels r, IdentifiantValeur mode) {
        return new ConstatDuService(new Statut(r.statutRealise(), NatureDeRealisation.REALISE), r.service(),
                Optional.of(new Realisation(new Intervalle(DEBUT, DEBUT.plusSeconds(3_600)), Duration.ofMinutes(45),
                        "Domicile", Set.of(), Optional.of(mode))), Optional.empty());
    }

    @Test
    @DisplayName("chaque mécanisme à preuve se relit à l'identique; un service peut n'avoir pas d'usager")
    default void preuves() {
        Referentiels r = referentiels(etablissementNeuf());
        String recapitulatif = "Soins de plaie\nSignataire : Jeanne Roy (l'usager)\nSignature : tracé";
        ServiceRendu signe = confirme(r, Optional.empty(), ModeDeConfirmation.SIGNATURE_DE_L_USAGER,
                new SignatureDeLUsager("Jeanne Roy", QualiteDuSignataire.USAGER,
                        Optional.of(new TraceManuscrite("M 1 2 L 30 40 L 50 60 L 70 80 L 90 100 L 110 120")), recapitulatif,
                        new SceauDeLaPreuve("VINA-SIGN", SceauDeLaPreuve.empreinteDe(recapitulatif),
                                Optional.of("jeton-horodate"), true, DEBUT.plusSeconds(3_900))));
        ServiceRendu situe = confirme(r, Optional.of(new IdentifiantUsager(UUID.randomUUID())),
                ModeDeConfirmation.GEOLOCALISATION, new PositionALaConfirmation(ConstatDePosition.DANS_LA_ZONE,
                        Optional.of(100), new ReglesDePosition(250, 100)));
        ServiceRendu sansPreuve = confirme(r, Optional.of(new IdentifiantUsager(UUID.randomUUID())),
                ModeDeConfirmation.PAR_L_INTERVENANT, null);
        depot().confirmer(signe);
        depot().confirmer(situe);
        depot().confirmer(sansPreuve);

        assertMemeService(depot().parIdentifiant(dans(r.etablissement()), signe.identifiant()).orElseThrow(), signe);
        assertMemeService(depot().parIdentifiant(dans(r.etablissement()), situe.identifiant()).orElseThrow(), situe);
        assertMemeService(depot().parIdentifiant(dans(r.etablissement()), sansPreuve.identifiant()).orElseThrow(),
                sansPreuve);
    }

    /** Une ligne écrite comme une migration : la base refuse toute réécriture d'une version ou d'une preuve. */
    private void ecrireCommeAvantLArrondi(ServiceRendu situe, Referentiels r) {
        ServiceRendu.Entete e = situe.entete();
        VersionDuServiceRendu v = situe.versions().get(0);
        UUID usager = e.usager().orElseThrow().valeur();
        jdbcDeLApplication().update("insert into service_rendu (identifiant, etablissement, usager_id, equipe_id, "
                        + "occurrence_id, intervention_id) values (?, ?, ?, ?, ?, ?)", dialecte().versBase(e.identifiant()),
                r.etablissement().code(), dialecte().versBase(usager), dialecte().versBase(e.equipe().valeur()),
                dialecte().versBase(e.occurrence()), dialecte().versBase(e.intervention()));
        jdbcDeLApplication().update("insert into service_rendu_version (identifiant, service_rendu_id, etablissement, "
                        + "usager_id, numero, statut_valeur_id, nature, service_valeur_id, debut, fin, duree_minutes, lieu, "
                        + "auteur, signee_a, mecanisme) values (?, ?, ?, ?, 1, ?, 'REALISE', ?, ?, ?, 45, 'Domicile', "
                        + "'inf.roy', ?, 'GEOLOCALISATION')", dialecte().versBase(v.identifiant()),
                dialecte().versBase(e.identifiant()), r.etablissement().code(), dialecte().versBase(usager),
                dialecte().versBase(r.statutRealise().valeur()), dialecte().versBase(r.service().valeur()),
                enBase(DEBUT), enBase(DEBUT.plusSeconds(3_600)), enBase(DEBUT.plusSeconds(4_000)));
        jdbcDeLApplication().update("insert into preuve_de_confirmation (version_id, etablissement, usager_id, "
                        + "mecanisme, constat_de_position, distance_metres, tolerance_metres) values (?, ?, ?, "
                        + "'GEOLOCALISATION', 'HORS_DE_LA_ZONE', 300, 250)", dialecte().versBase(v.identifiant()),
                r.etablissement().code(), dialecte().versBase(usager));
    }

    private static LocalDateTime enBase(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    @Test
    @DisplayName("une preuve de position écrite avant que l'arrondi ne se règle se relit à l'arrondi de 50 m")
    default void positionSansArrondi() {
        Referentiels r = referentiels(etablissementNeuf());
        ServiceRendu.Entete entete = new ServiceRendu.Entete(UUID.randomUUID(), r.etablissement(), UUID.randomUUID(),
                UUID.randomUUID(), new IdentifiantEquipe(UUID.randomUUID()),
                Optional.of(new IdentifiantUsager(UUID.randomUUID())));
        ServiceRendu situe = ServiceRendu.confirmer(entete, new VersionDuServiceRendu(UUID.randomUUID(), 1,
                realise(r, Set.of()), new Signature("inf.roy", DEBUT.plusSeconds(4_000),
                ModeDeConfirmation.GEOLOCALISATION, Optional.empty(), Optional.of(new PositionALaConfirmation(
                ConstatDePosition.HORS_DE_LA_ZONE, Optional.of(300), new ReglesDePosition(250, 50)))),
                Optional.empty()));
        ecrireCommeAvantLArrondi(situe, r);

        assertMemeService(depot().parIdentifiant(dans(r.etablissement()), situe.identifiant()).orElseThrow(), situe);
    }

    @Test
    @DisplayName("les services se lisent par occurrence, par occurrences et par usager")
    default void lectures() {
        Referentiels r = referentiels(etablissementNeuf());
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        ServiceRendu premier = confirme(r, Optional.of(usager), ModeDeConfirmation.PAR_L_INTERVENANT, null);
        ServiceRendu second = confirme(r, Optional.of(usager), ModeDeConfirmation.PAR_L_INTERVENANT, null);
        ServiceRendu autre = confirme(r, Optional.of(new IdentifiantUsager(UUID.randomUUID())),
                ModeDeConfirmation.PAR_L_INTERVENANT, null);
        List.of(premier, second, autre).forEach(depot()::confirmer);

        assertMemeService(depot().deLOccurrence(dans(r.etablissement()), second.entete().occurrence()).orElseThrow(),
                second);
        assertThat(depot().deLOccurrence(dans(r.etablissement()), UUID.randomUUID())).isEmpty();
        assertThat(depot().desOccurrences(dans(r.etablissement()), List.of(premier.entete().occurrence(),
                autre.entete().occurrence(), UUID.randomUUID()))).containsOnlyKeys(premier.entete().occurrence(),
                autre.entete().occurrence());
        assertThat(depot().desOccurrences(dans(r.etablissement()), List.of())).isEmpty();
        assertThat(depot().deLUsager(dans(r.etablissement()), usager)).extracting(ServiceRendu::identifiant)
                .containsExactlyInAnyOrder(premier.identifiant(), second.identifiant());
        assertThat(depot().parIdentifiant(dans(r.etablissement()), UUID.randomUUID())).isEmpty();
    }

    @Test
    @DisplayName("un autre établissement ne lit aucun service rendu, ni aucune correction en attente")
    default void rienNeFranchitLEtablissement() {
        Referentiels r = referentiels(etablissementNeuf());
        IdentifiantUsager usager = new IdentifiantUsager(UUID.randomUUID());
        ServiceRendu service = confirme(r, Optional.of(usager), ModeDeConfirmation.PAR_L_INTERVENANT, null);
        depot().confirmer(service);
        depot().ajouter(service, service.proposer(UUID.randomUUID(), realise(r, Set.of(r.pansement())),
                new Signature("inf.roy", DEBUT.plusSeconds(9_000), ModeDeConfirmation.PAR_L_INTERVENANT,
                        Optional.empty()), "Une seule tâche"));
        IdentifiantEtablissement ailleurs = etablissementNeuf();

        assertThat(depot().parIdentifiant(dans(ailleurs), service.identifiant())).isEmpty();
        assertThat(depot().deLOccurrence(dans(ailleurs), service.entete().occurrence())).isEmpty();
        assertThat(depot().deLUsager(dans(ailleurs), usager)).isEmpty();
        assertThat(depot().aCorrectionEnAttente(dans(ailleurs))).isEmpty();
        assertThat(depot().aCorrectionEnAttente(dans(r.etablissement()))).hasSize(1);
    }
}
