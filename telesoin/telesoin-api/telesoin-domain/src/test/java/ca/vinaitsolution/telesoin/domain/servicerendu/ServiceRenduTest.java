package ca.vinaitsolution.telesoin.domain.servicerendu;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Lot G — critères 7.1, 7.2, 7.3, 7.5 et 7.6 du Devis (ADR-0043) : ce qu'on affirme d'un service rendu,
 * sa justification, les mécanismes de confirmation, et la correction par ajout de versions approuvées par
 * une autre personne que leur auteur.
 */
@DisplayName("Service rendu (critères 7.1 à 7.3, 7.5, 7.6)")
class ServiceRenduTest {

    static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("ESSAI");
    static final IdentifiantEquipe EQUIPE = new IdentifiantEquipe(new UUID(2, 1));
    static final IdentifiantUsager USAGER = new IdentifiantUsager(new UUID(3, 1));
    static final IdentifiantValeur SOINS = new IdentifiantValeur(new UUID(1, 1));
    static final IdentifiantValeur AIDE = new IdentifiantValeur(new UUID(1, 2));
    static final IdentifiantValeur MOTIF = new IdentifiantValeur(new UUID(5, 1));
    static final Instant DEBUT = Instant.parse("2027-03-01T14:00:00Z");
    static final Instant FIN = Instant.parse("2027-03-01T15:00:00Z");
    static final Intervalle HEURE = new Intervalle(DEBUT, FIN);

    static Statut statut(NatureDeRealisation nature) {
        return new Statut(new IdentifiantValeur(new UUID(6, nature.ordinal())), nature);
    }

    static Realisation realisation(Duration duree) {
        return new Realisation(HEURE, duree, "Domicile", Set.of(new IdentifiantValeur(new UUID(7, 1))));
    }

    static ConstatDuService realise() {
        return new ConstatDuService(statut(NatureDeRealisation.REALISE), SOINS,
                Optional.of(realisation(Duration.ofMinutes(50))), Optional.empty());
    }

    static ConstatDuService nonRealise() {
        return new ConstatDuService(statut(NatureDeRealisation.NON_REALISE), SOINS, Optional.empty(),
                Optional.of(new Justification(MOTIF, Optional.empty())));
    }

    static Signature signature(String auteur) {
        return new Signature(auteur, FIN.plusSeconds(60), ModeDeConfirmation.PAR_L_INTERVENANT, Optional.empty());
    }

    static ServiceRendu.Entete entete() {
        return new ServiceRendu.Entete(UUID.randomUUID(), ICI, UUID.randomUUID(), UUID.randomUUID(), EQUIPE,
                Optional.of(USAGER));
    }

    static ServiceRendu confirme() {
        return ServiceRendu.confirmer(entete(),
                new VersionDuServiceRendu(UUID.randomUUID(), 1, realise(), signature("inf.tremblay"), Optional.empty()));
    }

    @Nested
    @DisplayName("Ce qu'on affirme du service (7.1, 7.2)")
    class Constat {

        @Test
        @DisplayName("les sept natures disent si le service a eu lieu, s'il est entier et ce qu'il faut justifier")
        void natures() {
            assertThat(EnumSet.allOf(NatureDeRealisation.class).stream().filter(NatureDeRealisation::aEteRendu))
                    .containsExactly(NatureDeRealisation.REALISE, NatureDeRealisation.PARTIELLEMENT_REALISE);
            assertThat(NatureDeRealisation.REALISE.estEntierementRealise()).isTrue();
            assertThat(NatureDeRealisation.PARTIELLEMENT_REALISE.estEntierementRealise()).isFalse();
            assertThat(NatureDeRealisation.REALISE.exigeUneJustificationParDefaut()).isFalse();
            assertThat(NatureDeRealisation.REFUSE.exigeUneJustificationParDefaut()).isTrue();
            assertThat(NatureDeRealisation.REMPLACE.parametre()).isEqualTo("justificationRemplace");
        }

        @Test
        @DisplayName("un statut nomme sa valeur et sa nature")
        void statutComplet() {
            assertThatThrownBy(() -> new Statut(null, NatureDeRealisation.REALISE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Statut(SOINS, null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("la réalisation dit quand, combien de temps — au plus l'écart début-fin —, où et quoi")
        void realisationBornee() {
            assertThatThrownBy(() -> new Realisation(null, Duration.ofMinutes(10), "Domicile", Set.of()))
                    .hasMessageContaining("commencé");
            assertThatThrownBy(() -> new Realisation(HEURE, null, "Domicile", Set.of())).hasMessageContaining("durée");
            assertThatThrownBy(() -> new Realisation(HEURE, Duration.ofSeconds(30), "Domicile", Set.of()))
                    .hasMessageContaining("durée");
            assertThatThrownBy(() -> new Realisation(HEURE, Duration.ofMinutes(61), "Domicile", Set.of()))
                    .hasMessageContaining("durée");
            assertThatThrownBy(() -> new Realisation(HEURE, Duration.ofMinutes(10), null, Set.of()))
                    .hasMessageContaining("où");
            assertThatThrownBy(() -> new Realisation(HEURE, Duration.ofMinutes(10), "  ", Set.of()))
                    .hasMessageContaining("où");
            assertThatThrownBy(() -> new Realisation(HEURE, Duration.ofMinutes(10), "x".repeat(301), Set.of()))
                    .hasMessageContaining("300");

            Realisation sansTache = new Realisation(HEURE, Duration.ofMinutes(60), "  Domicile  ", null);
            assertThat(sansTache.lieu()).isEqualTo("Domicile");
            assertThat(sansTache.taches()).isEmpty();
            assertThat(realisation(Duration.ofMinutes(5)).taches()).hasSize(1);
        }

        @Test
        @DisplayName("US-623 (Q19) : la réalisation porte son mode s'il est dit, « non précisé » sinon")
        void modeDeRealisation() {
            IdentifiantValeur visio = new IdentifiantValeur(new UUID(8, 1));
            Realisation avecMode = new Realisation(HEURE, Duration.ofMinutes(30), "Domicile", Set.of(),
                    Optional.of(visio));
            assertThat(avecMode.mode()).contains(visio);
            assertThat(new Realisation(HEURE, Duration.ofMinutes(30), "Domicile", Set.of(), null).mode()).isEmpty();
            assertThat(realisation(Duration.ofMinutes(5)).mode()).isEmpty();
        }

        @Test
        @DisplayName("un service rendu porte sa réalisation; un service qui n'a pas eu lieu n'en porte aucune")
        void coherence() {
            assertThatThrownBy(() -> new ConstatDuService(null, SOINS, Optional.empty(), Optional.empty()))
                    .hasMessageContaining("statut");
            assertThatThrownBy(() -> new ConstatDuService(statut(NatureDeRealisation.REALISE), null,
                    Optional.empty(), Optional.empty())).hasMessageContaining("nomme le service");
            assertThatThrownBy(() -> new ConstatDuService(statut(NatureDeRealisation.PARTIELLEMENT_REALISE), SOINS,
                    null, null)).hasMessageContaining("même en partie");
            assertThatThrownBy(() -> new ConstatDuService(statut(NatureDeRealisation.ANNULE), SOINS,
                    Optional.of(realisation(Duration.ofMinutes(5))), Optional.empty()))
                    .hasMessageContaining("n'a pas eu lieu");
            assertThatThrownBy(() -> new ConstatDuService(statut(NatureDeRealisation.REALISE), SOINS,
                    Optional.of(realisation(Duration.ofMinutes(5))),
                    Optional.of(new Justification(MOTIF, Optional.empty())))).hasMessageContaining("rien à justifier");

            ConstatDuService partiel = new ConstatDuService(statut(NatureDeRealisation.PARTIELLEMENT_REALISE), SOINS,
                    Optional.of(realisation(Duration.ofMinutes(20))), null);
            assertThat(partiel.justification()).isEmpty();
            assertThat(partiel.nature()).isEqualTo(NatureDeRealisation.PARTIELLEMENT_REALISE);
            assertThat(new ConstatDuService(statut(NatureDeRealisation.REFUSE), SOINS, null, null).realisation())
                    .isEmpty();
        }

        @Test
        @DisplayName("on confirme ce qui a eu lieu, jamais ce qui reste à venir")
        void accompli() {
            assertThatThrownBy(() -> realise().exigerAccompliAvant(FIN.minusSeconds(1)))
                    .hasMessageContaining("encore à venir");
            realise().exigerAccompliAvant(FIN);
            nonRealise().exigerAccompliAvant(DEBUT.minusSeconds(3600));
        }
    }

    @Nested
    @DisplayName("Justification d'un service qui n'est pas entièrement réalisé (7.3)")
    class Justifications {

        @Test
        @DisplayName("une justification nomme son motif; sa précision est bornée et facultative")
        void justification() {
            assertThatThrownBy(() -> new Justification(null, Optional.empty())).hasMessageContaining("motif");
            assertThat(new Justification(MOTIF, null).precision()).isEmpty();
            assertThat(new Justification(MOTIF, Optional.of("   ")).precision()).isEmpty();
            assertThat(new Justification(MOTIF, Optional.of("  Absent  ")).precision()).contains("Absent");
            assertThatThrownBy(() -> new Justification(MOTIF, Optional.of("x".repeat(501))))
                    .hasMessageContaining("500");
        }

        @Test
        @DisplayName("un motif qui exige une précision la refuse absente")
        void precisionExigee() {
            assertThatThrownBy(() -> Justification.selon(MOTIF, true, " ")).hasMessageContaining("précision");
            assertThat(Justification.selon(MOTIF, true, "Porte close").precision()).contains("Porte close");
            assertThat(Justification.selon(MOTIF, false, null).precision()).isEmpty();
        }

        @Test
        @DisplayName("la règle de l'établissement : par défaut, tout ce qui n'est pas entier se justifie")
        void regle() {
            RegleDeJustification parDefaut = RegleDeJustification.parDefaut();
            assertThat(parDefaut.exige(NatureDeRealisation.REALISE)).isFalse();
            assertThat(parDefaut.exige(NatureDeRealisation.REPORTE)).isTrue();
            assertThat(new RegleDeJustification(null).exigees()).isEmpty();
            assertThat(new RegleDeJustification(Set.of(NatureDeRealisation.REALISE, NatureDeRealisation.REFUSE))
                    .exigees()).containsExactly(NatureDeRealisation.REFUSE);

            ConstatDuService sansMotif = new ConstatDuService(statut(NatureDeRealisation.NON_REALISE), SOINS,
                    Optional.empty(), Optional.empty());
            assertThatThrownBy(() -> parDefaut.exigerJustifie(sansMotif)).hasMessageContaining("motif");
            parDefaut.exigerJustifie(nonRealise());
            new RegleDeJustification(Set.of()).exigerJustifie(sansMotif);
        }
    }

    @Nested
    @DisplayName("Mécanismes de confirmation et règles de l'établissement (7.4, 7.6)")
    class Regles {

        @Test
        @DisplayName("deux mécanismes : l'intervenant, ou une saisie a posteriori qui cite sa provenance")
        void mecanismes() {
            assertThat(ModeDeConfirmation.PAR_L_INTERVENANT.exigeUneProvenance()).isFalse();
            assertThat(ModeDeConfirmation.SAISIE_ADMINISTRATIVE.exigeUneProvenance()).isTrue();
            assertThat(ModeDeConfirmation.SAISIE_ADMINISTRATIVE.parametre()).isEqualTo("saisieAdministrative");
        }

        @Test
        @DisplayName("sans réglage, aucun mécanisme n'est offert, tout se justifie, la tolérance est de 15 minutes")
        void parDefaut() {
            ReglesDesServicesRendus vides = new ReglesDesServicesRendus(null, null, null);
            assertThat(vides.modesOfferts()).isEmpty();
            assertThat(vides.justification()).isEqualTo(RegleDeJustification.parDefaut());
            assertThat(vides.tolerance()).isEqualTo(Duration.ofMinutes(15));
            assertThat(new ReglesDesServicesRendus(Set.of(), null, Duration.ofMinutes(-1)).tolerance())
                    .isEqualTo(Duration.ofMinutes(15));
            assertThat(ReglesDesServicesRendus.parDefaut().modesOfferts()).hasSize(3);

            ReglesDesServicesRendus intervenantSeul = new ReglesDesServicesRendus(
                    Set.of(ModeDeConfirmation.PAR_L_INTERVENANT), new RegleDeJustification(Set.of()), Duration.ZERO);
            assertThat(intervenantSeul.tolerance()).isZero();
            assertThat(intervenantSeul.offre(ModeDeConfirmation.SAISIE_ADMINISTRATIVE)).isFalse();
            intervenantSeul.exigerOffert(ModeDeConfirmation.PAR_L_INTERVENANT);
            assertThatThrownBy(() -> intervenantSeul.exigerOffert(ModeDeConfirmation.SAISIE_ADMINISTRATIVE))
                    .hasMessageContaining("n'est pas offert");
            assertThatThrownBy(() -> intervenantSeul.exigerOffert(null)).hasMessageContaining("n'est pas offert");
        }

        @Test
        @DisplayName("une signature nomme son auteur, sa date, son mécanisme, et sa provenance si elle l'exige")
        void signature() {
            Instant le = FIN;
            assertThatThrownBy(() -> new Signature(null, le, ModeDeConfirmation.PAR_L_INTERVENANT, null))
                    .hasMessageContaining("auteur");
            assertThatThrownBy(() -> new Signature(" ", le, ModeDeConfirmation.PAR_L_INTERVENANT, null))
                    .hasMessageContaining("auteur");
            assertThatThrownBy(() -> new Signature("adm", null, ModeDeConfirmation.PAR_L_INTERVENANT, null))
                    .hasMessageContaining("auteur");
            assertThatThrownBy(() -> new Signature("adm", le, null, null)).hasMessageContaining("mécanisme");
            assertThatThrownBy(() -> new Signature("adm", le, ModeDeConfirmation.SAISIE_ADMINISTRATIVE,
                    Optional.of("  "))).hasMessageContaining("provenance");
            assertThatThrownBy(() -> new Signature("adm", le, ModeDeConfirmation.SAISIE_ADMINISTRATIVE,
                    Optional.of("x".repeat(501)))).hasMessageContaining("500");
            assertThat(new Signature("adm", le, ModeDeConfirmation.SAISIE_ADMINISTRATIVE,
                    Optional.of(" Feuille de route ")).provenance()).contains("Feuille de route");
            assertThat(new Signature("inf", le, ModeDeConfirmation.PAR_L_INTERVENANT, null).provenance()).isEmpty();
        }
    }

    @Nested
    @DisplayName("Versions, corrections et décisions (7.5)")
    class Versions {

        @Test
        @DisplayName("une version a un numéro, un constat et une signature; seule une correction porte un motif")
        void version() {
            Signature signee = signature("inf");
            assertThatThrownBy(() -> new VersionDuServiceRendu(null, 1, realise(), signee, null))
                    .hasMessageContaining("numéro");
            assertThatThrownBy(() -> new VersionDuServiceRendu(UUID.randomUUID(), 0, realise(), signee, null))
                    .hasMessageContaining("numéro");
            assertThatThrownBy(() -> new VersionDuServiceRendu(UUID.randomUUID(), 1, null, signee, null))
                    .hasMessageContaining("numéro");
            assertThatThrownBy(() -> new VersionDuServiceRendu(UUID.randomUUID(), 1, realise(), null, null))
                    .hasMessageContaining("numéro");
            assertThatThrownBy(() -> new VersionDuServiceRendu(UUID.randomUUID(), 2, realise(), signee,
                    Optional.of(" "))).hasMessageContaining("pourquoi");
            assertThatThrownBy(() -> new VersionDuServiceRendu(UUID.randomUUID(), 1, realise(), signee,
                    Optional.of("Erreur"))).hasMessageContaining("n'est pas une correction");
            assertThatThrownBy(() -> new VersionDuServiceRendu(UUID.randomUUID(), 2, realise(), signee,
                    Optional.of("x".repeat(501)))).hasMessageContaining("500");

            assertThat(new VersionDuServiceRendu(UUID.randomUUID(), 1, realise(), signee, null).estUneCorrection())
                    .isFalse();
            assertThat(new VersionDuServiceRendu(UUID.randomUUID(), 2, realise(), signee, Optional.of(" Durée "))
                    .motifDeCorrection()).contains("Durée");
        }

        @Test
        @DisplayName("une décision vise une correction et nomme son auteur; un refus dit pourquoi")
        void decision() {
            UUID version = UUID.randomUUID();
            assertThatThrownBy(() -> new DecisionSurCorrection(null, version, true, "pil", FIN, null))
                    .hasMessageContaining("vise");
            assertThatThrownBy(() -> new DecisionSurCorrection(UUID.randomUUID(), null, true, "pil", FIN, null))
                    .hasMessageContaining("vise");
            assertThatThrownBy(() -> new DecisionSurCorrection(UUID.randomUUID(), version, true, null, FIN, null))
                    .hasMessageContaining("vise");
            assertThatThrownBy(() -> new DecisionSurCorrection(UUID.randomUUID(), version, true, " ", FIN, null))
                    .hasMessageContaining("vise");
            assertThatThrownBy(() -> new DecisionSurCorrection(UUID.randomUUID(), version, true, "pil", null, null))
                    .hasMessageContaining("vise");
            assertThatThrownBy(() -> new DecisionSurCorrection(UUID.randomUUID(), version, false, "pil", FIN,
                    Optional.of(" "))).hasMessageContaining("pourquoi");
            assertThatThrownBy(() -> new DecisionSurCorrection(UUID.randomUUID(), version, false, "pil", FIN,
                    Optional.of("x".repeat(501)))).hasMessageContaining("500");
            assertThat(new DecisionSurCorrection(UUID.randomUUID(), version, true, "pil", FIN, null).motif()).isEmpty();
        }

        @Test
        @DisplayName("l'en-tête cite l'occurrence, son intervention, son équipe et son établissement")
        void enteteComplet() {
            UUID id = UUID.randomUUID();
            assertThatThrownBy(() -> new ServiceRendu.Entete(null, ICI, id, id, EQUIPE, null))
                    .hasMessageContaining("occurrence");
            assertThatThrownBy(() -> new ServiceRendu.Entete(id, null, id, id, EQUIPE, null))
                    .hasMessageContaining("occurrence");
            assertThatThrownBy(() -> new ServiceRendu.Entete(id, ICI, null, id, EQUIPE, null))
                    .hasMessageContaining("occurrence");
            assertThatThrownBy(() -> new ServiceRendu.Entete(id, ICI, id, null, EQUIPE, null))
                    .hasMessageContaining("occurrence");
            assertThatThrownBy(() -> new ServiceRendu.Entete(id, ICI, id, id, null, null))
                    .hasMessageContaining("occurrence");
            assertThat(new ServiceRendu.Entete(id, ICI, id, id, EQUIPE, null).usager()).isEmpty();
        }

        @Test
        @DisplayName("un service rendu naît de sa confirmation, et se relit avec au moins elle")
        void naissance() {
            VersionDuServiceRendu confirmation =
                    new VersionDuServiceRendu(UUID.randomUUID(), 1, realise(), signature("inf"), null);
            VersionDuServiceRendu deuxieme =
                    new VersionDuServiceRendu(UUID.randomUUID(), 2, nonRealise(), signature("inf"), Optional.of("x"));
            assertThatThrownBy(() -> ServiceRendu.confirmer(null, confirmation)).hasMessageContaining("naît");
            assertThatThrownBy(() -> ServiceRendu.confirmer(entete(), null)).hasMessageContaining("naît");
            assertThatThrownBy(() -> ServiceRendu.confirmer(entete(), deuxieme)).hasMessageContaining("naît");
            assertThatThrownBy(() -> ServiceRendu.reconstituer(null, List.of(confirmation), List.of()))
                    .hasMessageContaining("relu");
            assertThatThrownBy(() -> ServiceRendu.reconstituer(entete(), null, List.of())).hasMessageContaining("relu");
            assertThatThrownBy(() -> ServiceRendu.reconstituer(entete(), List.of(), List.of()))
                    .hasMessageContaining("relu");

            ServiceRendu.Entete entete = entete();
            ServiceRendu relu = ServiceRendu.reconstituer(entete, List.of(deuxieme, confirmation), null);
            assertThat(relu.versions()).extracting(VersionDuServiceRendu::numero).containsExactly(1, 2);
            assertThat(relu.decisions()).isEmpty();
            assertThat(relu.entete()).isEqualTo(entete);
            assertThat(relu.identifiant()).isEqualTo(entete.identifiant());
            assertThat(relu.version(2)).isEqualTo(deuxieme);
            assertThatThrownBy(() -> relu.version(3)).hasMessageContaining("version 3");
        }

        @Test
        @DisplayName("une correction approuvée par une autre personne remplace la confirmation")
        void approbation() {
            ServiceRendu service = confirme();
            VersionDuServiceRendu confirmation = service.enVigueur();
            VersionDuServiceRendu correction = service.proposer(UUID.randomUUID(), nonRealise(),
                    signature("inf.tremblay"), "Usager absent à l'arrivée");

            assertThat(service.correctionEnAttente()).contains(correction);
            assertThat(service.enVigueur()).isEqualTo(confirmation);
            assertThat(service.situation(correction)).isEqualTo(ServiceRendu.Situation.EN_ATTENTE);
            assertThatThrownBy(() -> service.proposer(UUID.randomUUID(), realise(), signature("inf"), "Autre"))
                    .hasMessageContaining("attend déjà");
            assertThatThrownBy(() -> service.decider(UUID.randomUUID(), 2, true, "inf.tremblay", FIN, null))
                    .hasMessageContaining("propre correction");
            assertThatThrownBy(() -> service.decider(UUID.randomUUID(), 3, true, "pil", FIN, null))
                    .hasMessageContaining("version 3");

            DecisionSurCorrection decision = service.decider(UUID.randomUUID(), 2, true, "pil.roy", FIN, null);
            assertThat(service.decision(correction)).contains(decision);
            assertThat(service.enVigueur()).isEqualTo(correction);
            assertThat(service.correctionEnAttente()).isEmpty();
            assertThat(service.situation(correction)).isEqualTo(ServiceRendu.Situation.EN_VIGUEUR);
            assertThat(service.situation(confirmation)).isEqualTo(ServiceRendu.Situation.REMPLACEE);
            assertThat(service.decisions()).containsExactly(decision);
        }

        @Test
        @DisplayName("une correction refusée n'a jamais valu; une correction qui ne change rien est refusée")
        void refus() {
            ServiceRendu service = confirme();
            assertThatThrownBy(() -> service.proposer(UUID.randomUUID(), realise(), signature("inf"), "Rien"))
                    .hasMessageContaining("ne change rien");
            VersionDuServiceRendu correction = service.proposer(UUID.randomUUID(), nonRealise(), signature("inf"),
                    "Erreur de saisie");
            service.decider(UUID.randomUUID(), 2, false, "pil.roy", FIN, "La feuille de route dit le contraire");

            assertThat(service.situation(correction)).isEqualTo(ServiceRendu.Situation.REFUSEE);
            assertThat(service.enVigueur().numero()).isEqualTo(1);
            assertThatThrownBy(() -> service.decider(UUID.randomUUID(), 2, true, "pil.roy", FIN, null))
                    .hasMessageContaining("n'attend aucune");
            assertThat(service.proposer(UUID.randomUUID(), nonRealise(), signature("inf"), "Nouvelle demande")
                    .numero()).isEqualTo(3);
        }
    }

    @Nested
    @DisplayName("Occurrence prévue et autorisation lues des autres modules")
    class Lectures {

        @Test
        @DisplayName("une occurrence prévue a son intervention, son équipe, sa période et son service")
        void occurrencePrevue() {
            UUID id = UUID.randomUUID();
            var jour = HEURE.debut().atZone(java.time.ZoneOffset.UTC).toLocalDate();
            Duration heure = Duration.ofHours(1);
            List<Runnable> incompletes = List.of(
                    () -> new OccurrencePrevue(null, id, ICI, EQUIPE, null, jour, HEURE, false, null, SOINS, "", heure,
                            null, null),
                    () -> new OccurrencePrevue(id, null, ICI, EQUIPE, null, jour, HEURE, false, null, SOINS, "", heure,
                            null, null),
                    () -> new OccurrencePrevue(id, id, null, EQUIPE, null, jour, HEURE, false, null, SOINS, "", heure,
                            null, null),
                    () -> new OccurrencePrevue(id, id, ICI, null, null, jour, HEURE, false, null, SOINS, "", heure,
                            null, null),
                    () -> new OccurrencePrevue(id, id, ICI, EQUIPE, null, null, HEURE, false, null, SOINS, "", heure,
                            null, null),
                    () -> new OccurrencePrevue(id, id, ICI, EQUIPE, null, jour, null, false, null, SOINS, "", heure,
                            null, null),
                    () -> new OccurrencePrevue(id, id, ICI, EQUIPE, null, jour, HEURE, false, null, null, "", heure,
                            null, null),
                    () -> new OccurrencePrevue(id, id, ICI, EQUIPE, null, jour, HEURE, false, null, SOINS, "", null,
                            null, null));
            incompletes.forEach(incomplete -> assertThatThrownBy(incomplete::run)
                    .hasMessageContaining("occurrence prévue"));

            OccurrencePrevue minimale = new OccurrencePrevue(id, id, ICI, EQUIPE, null, jour, HEURE, false, null, SOINS,
                    "Domicile", heure, null, null);
            assertThat(minimale.usager()).isEmpty();
            assertThat(minimale.intervenants()).isEmpty();
            assertThat(minimale.demande()).isEmpty();
            assertThat(minimale.plan()).isEmpty();
            minimale.exigerActive();

            OccurrencePrevue annulee = new OccurrencePrevue(id, id, ICI, EQUIPE, Optional.of(USAGER), jour, HEURE, true,
                    Set.of("inf"), SOINS, "Domicile", heure, Optional.of(id), Optional.of(id));
            assertThatThrownBy(annulee::exigerActive).hasMessageContaining("annulée");
        }

        @Test
        @DisplayName("une autorisation sans service nommé n'en nomme aucun")
        void autorisation() {
            assertThat(new Autorisation(true, null).service()).isEmpty();
            assertThat(new Autorisation(false, Optional.of(SOINS)).service()).contains(SOINS);
        }
    }
}
