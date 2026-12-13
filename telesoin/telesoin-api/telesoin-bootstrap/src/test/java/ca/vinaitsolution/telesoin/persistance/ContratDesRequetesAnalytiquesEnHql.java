package ca.vinaitsolution.telesoin.persistance;

import static ca.vinaitsolution.telesoin.persistance.InterfacesEtEchangesDuContratJpa.enBase;
import static ca.vinaitsolution.telesoin.persistance.InterfacesEtEchangesDuContratJpa.issuesEnsemble;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.facturation.FaitsDeFacturation;
import ca.vinaitsolution.telesoin.domain.facturation.FaitsDuPrestataire;
import ca.vinaitsolution.telesoin.domain.facturation.ServicesConnus;
import ca.vinaitsolution.telesoin.domain.interfacage.BilanDeFlux;
import ca.vinaitsolution.telesoin.domain.interfacage.CodeDAccuse;
import ca.vinaitsolution.telesoin.domain.interfacage.CodeDErreurHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotMessagesDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.DirectionDeMessage;
import ca.vinaitsolution.telesoin.domain.interfacage.FaitICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.MessageDInterface;
import ca.vinaitsolution.telesoin.domain.interfacage.SourcesICLSC;
import ca.vinaitsolution.telesoin.domain.interfacage.StatutDeMessage;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partenaire.EntenteDePartenariat;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.EmptyResultDataAccessException;

/**
 * Contrat des trois adaptateurs du lot h-12b, dont les requêtes analytiques sont réécrites en HQL 6 (US-609-h12b,
 * ADR-0229, ADR-0259) — journal des messages d'interface et bilan des flux, statistiques à transmettre à I-CLSC,
 * faits du rapprochement des factures de prestataire —, joué sur chaque SGBD : les mêmes données donnent les mêmes
 * valeurs exactes (volumes, délais arrondis à la milliseconde, clés, intervenants retenus, durées) dans le même ordre
 * sur PostgreSQL et sur SQL Server, égalités départagées comprises; rien d'un autre établissement n'y entre.
 */
public interface ContratDesRequetesAnalytiquesEnHql extends PartenairesDuContratJpa, InterfacesEtEchangesDuContratJpa {

    /** Début de la période du bilan, à la microseconde : la précision des deux SGBD. */
    Instant DU = Instant.parse("2026-12-13T10:00:00.000000Z");
    Instant AU = DU.plusSeconds(10);
    /** L'instant de référence des statistiques à I-CLSC. */
    Instant T0 = Instant.parse("2026-11-10T14:00:00.123456Z");

    DepotMessagesDInterface depotDesMessages();

    SourcesICLSC sourcesICLSC();

    FaitsDeFacturation faitsDeFacturation();

    ServicesConnus servicesConnus();

    private DepotMessagesDInterface messages() {
        return sousLaPortee(DepotMessagesDInterface.class, depotDesMessages());
    }

    private SourcesICLSC sources() {
        return sousLaPortee(SourcesICLSC.class, sourcesICLSC());
    }

    private Object id(UUID valeur) {
        return dialecte().versBase(valeur);
    }

    private UUID uuidLu(String sql, UUID cle) {
        return UUID.fromString(jdbcDeLApplication().queryForObject(sql, String.class, id(cle)));
    }

    /**
     * Deux identifiants rangés à l'inverse l'un de l'autre selon l'ordre natif de chaque SGBD : le premier est le plus
     * petit en texte, le plus grand pour SQL Server, qui compare d'abord le dernier groupe d'un {@code uniqueidentifier}.
     */
    private static List<UUID> egalesAInverser() {
        String milieu = UUID.randomUUID().toString().substring(8, 23);
        String tete = UUID.randomUUID().toString().substring(1, 8);
        return List.of(UUID.fromString("0" + tete + milieu + "-ffffffffffff"),
                UUID.fromString("f" + tete + milieu + "-000000000000"));
    }

    // ---------------------------------------------------------------- journal des messages et bilan des flux

    private static MessageDInterface.Traitement traitement(StatutDeMessage statut, Instant le) {
        return switch (statut) {
            case EN_ERREUR -> new MessageDInterface.Traitement(statut, CodeDAccuse.AE,
                    Optional.of(CodeDErreurHl7.IDENTIFIANT_INCONNU), "PID", "Usager inconnu", "systeme", le);
            case REJETE -> new MessageDInterface.Traitement(statut, CodeDAccuse.AR,
                    Optional.of(CodeDErreurHl7.TYPE_DE_MESSAGE_NON_PRIS_EN_CHARGE), "MSH", "Type refusé", "systeme",
                    le);
            default -> MessageDInterface.Traitement.traite("Fait.", "systeme", le);
        };
    }

    private static MessageDInterface message(UUID identifiant, IdentifiantEtablissement ici, String flux,
                                             DirectionDeMessage direction, Instant date, Instant recu,
                                             StatutDeMessage statut) {
        return new MessageDInterface(identifiant, ici, flux, direction, new MessageDInterface.Provenance("SIC",
                "ADT^A08", "MSG-" + identifiant, "2.5.1", Optional.ofNullable(date)), recu, "a".repeat(64),
                List.of(traitement(statut, recu)));
    }

    /** Un message consigné par le dépôt essayé, avec son contenu. */
    private MessageDInterface consigne(IdentifiantEtablissement ici, String flux, DirectionDeMessage direction,
                                       Instant date, Instant recu, StatutDeMessage statut) {
        return consigne(message(UUID.randomUUID(), ici, flux, direction, date, recu, statut));
    }

    private MessageDInterface consigne(MessageDInterface message) {
        assertThat(messages().consigner(message, ("MSH|" + message.identifiant()).getBytes(StandardCharsets.UTF_8)))
                .isTrue();
        return message;
    }

    private static DepotMessagesDInterface.Recherche recherche(String flux, StatutDeMessage statut, int limite) {
        return new DepotMessagesDInterface.Recherche(Optional.ofNullable(flux), Optional.ofNullable(statut), DU, AU,
                limite);
    }

    @Test
    @DisplayName("journal : consigné une fois par provenance, même ensemble; relu avec ses traitements et son contenu; "
            + "recherche par flux et statut courant, la plus récente d'abord, égalités départagées à l'identique")
    default void journalDesMessages() throws Exception {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        ContexteAutorisation contexte = ContexteAutorisation.systeme(ici);
        MessageDInterface premier = consigne(ici, "adt", DirectionDeMessage.ENTRANT, DU, DU.plusSeconds(1),
                StatutDeMessage.EN_ERREUR);
        MessageDInterface rejete = consigne(ici, "adt", DirectionDeMessage.ENTRANT, null, DU.plusSeconds(2),
                StatutDeMessage.REJETE);
        MessageDInterface autreFlux = consigne(ici, "iclsc", DirectionDeMessage.SORTANT, null, DU.plusSeconds(3),
                StatutDeMessage.TRAITE);
        List<UUID> egales = egalesAInverser();
        MessageDInterface egalApres = consigne(message(egales.get(1), ici, "egal", DirectionDeMessage.ENTRANT, null,
                DU.plusSeconds(4), StatutDeMessage.TRAITE));
        MessageDInterface egalAvant = consigne(message(egales.get(0), ici, "egal", DirectionDeMessage.ENTRANT, null,
                DU.plusSeconds(4), StatutDeMessage.TRAITE));
        consigne(ici, "adt", DirectionDeMessage.ENTRANT, null, AU.plusNanos(1_000), StatutDeMessage.TRAITE);
        consigne(ailleurs, "adt", DirectionDeMessage.ENTRANT, null, DU.plusSeconds(1), StatutDeMessage.TRAITE);

        MessageDInterface repris = premier.reprendre(traitement(StatutDeMessage.TRAITE, DU.plusSeconds(5)));
        messages().ajouter(repris);
        MessageDInterface enDouble = repris.doublon("Reçu deux fois", "systeme", DU.plusSeconds(6));
        messages().ajouter(enDouble);
        assertThatThrownBy(() -> messages().ajouter(enDouble)).as("même rang")
                .isInstanceOf(DataIntegrityViolationException.class);
        MessageDInterface memeProvenance = new MessageDInterface(UUID.randomUUID(), ici, "adt",
                DirectionDeMessage.ENTRANT, premier.provenance(), DU.plusSeconds(7), "b".repeat(64),
                List.of(traitement(StatutDeMessage.TRAITE, DU.plusSeconds(7))));
        assertThat(messages().consigner(memeProvenance, new byte[] {9})).isFalse();
        assertThat(issuesEnsemble(() -> messages().consigner(new MessageDInterface(UUID.randomUUID(), ici, "course",
                DirectionDeMessage.ENTRANT, new MessageDInterface.Provenance("SIC", "ADT^A08", "COURSE", "2.5.1",
                Optional.empty()), AU.plusSeconds(60), "c".repeat(64), List.of(traitement(StatutDeMessage.TRAITE,
                AU.plusSeconds(60)))), new byte[] {1})))
                .as("ensemble : un seul le consigne, sans erreur").containsOnly(true, false).containsOnlyOnce(true);

        assertThat(messages().parProvenance(contexte, "adt", "SIC", premier.provenance().identifiantDeMessage()))
                .contains(enDouble);
        assertThat(enDouble.statut()).isEqualTo(StatutDeMessage.TRAITE);
        assertThat(messages().parIdentifiant(contexte, rejete.identifiant())).contains(rejete);
        assertThat(messages().parProvenance(contexte, "course", "SIC", "COURSE")).get()
                .extracting(lu -> lu.traitements().size()).isEqualTo(1);
        assertThat(messages().contenu(contexte, rejete.identifiant()))
                .isEqualTo(("MSH|" + rejete.identifiant()).getBytes(StandardCharsets.UTF_8));

        assertThat(messages().rechercher(contexte, recherche(null, null, 10))).as("toute la période, bornes comprises")
                .containsExactly(egalAvant, egalApres, autreFlux, rejete, enDouble);
        assertThat(messages().rechercher(contexte, recherche(null, null, 2))).containsExactly(egalAvant, egalApres);
        assertThat(messages().rechercher(contexte, recherche("adt", null, 10))).containsExactly(rejete, enDouble);
        assertThat(messages().rechercher(contexte, recherche("adt", StatutDeMessage.TRAITE, 10)))
                .as("statut courant : la reprise, pas le doublon ni la réception").containsExactly(enDouble);
        assertThat(messages().rechercher(contexte, recherche(null, StatutDeMessage.EN_ERREUR, 10))).isEmpty();
        assertThat(messages().rechercher(contexte, recherche(null, StatutDeMessage.REJETE, 10)))
                .containsExactly(rejete);

        ContexteAutorisation voisin = ContexteAutorisation.systeme(ailleurs);
        assertThat(messages().parIdentifiant(voisin, rejete.identifiant())).isEmpty();
        assertThat(messages().parProvenance(voisin, "adt", "SIC", rejete.provenance().identifiantDeMessage()))
                .isEmpty();
        assertThat(messages().rechercher(voisin, recherche("iclsc", null, 10))).isEmpty();
        assertThatThrownBy(() -> messages().contenu(voisin, rejete.identifiant()))
                .isInstanceOf(EmptyResultDataAccessException.class);
    }

    @Test
    @DisplayName("bilan des flux : volumes par statut courant, doublons, reprises, délais moyen et maximal arrondis "
            + "au plus proche, dernier reçu; bornes comprises; flux rangés en français; rien d'ailleurs")
    default void bilanDesFlux() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        ContexteAutorisation contexte = ContexteAutorisation.systeme(ici);
        // iclsc : délais de 1 000,250 ms et 2 000,750 ms — moyenne 1 500,5 ms, arrondie à 1 501 (et non 1 500).
        consigne(ici, "iclsc", DirectionDeMessage.SORTANT, DU, DU.plusNanos(1_000_250_000), StatutDeMessage.TRAITE);
        MessageDInterface repris = consigne(ici, "iclsc", DirectionDeMessage.SORTANT, DU,
                DU.plusNanos(2_000_750_000), StatutDeMessage.EN_ERREUR);
        repris = repris.reprendre(traitement(StatutDeMessage.TRAITE, DU.plusSeconds(8)));
        messages().ajouter(repris);
        messages().ajouter(repris.doublon("Reçu deux fois", "systeme", DU.plusSeconds(9)));
        consigne(ici, "iclsc", DirectionDeMessage.SORTANT, null, DU.plusSeconds(5), StatutDeMessage.REJETE);
        consigne(ici, "iclsc", DirectionDeMessage.SORTANT, DU.plusSeconds(7), DU.plusSeconds(6),
                StatutDeMessage.EN_ERREUR);
        // Écho : un délai d'une microseconde, arrondi à zéro milliseconde.
        consigne(ici, "Écho", DirectionDeMessage.ENTRANT, DU, DU.plusNanos(1_000), StatutDeMessage.TRAITE);
        // adt : sans date, aux deux bornes; hors période, juste après la fin.
        consigne(ici, "adt", DirectionDeMessage.ENTRANT, null, DU, StatutDeMessage.TRAITE);
        consigne(ici, "adt", DirectionDeMessage.ENTRANT, null, AU, StatutDeMessage.TRAITE);
        consigne(ici, "adt", DirectionDeMessage.ENTRANT, null, AU.plusNanos(1_000), StatutDeMessage.REJETE);
        consigne(ailleurs, "adt", DirectionDeMessage.ENTRANT, DU, DU.plusSeconds(1), StatutDeMessage.REJETE);

        assertThat(messages().bilan(contexte, DU, AU)).containsExactly(
                new BilanDeFlux("adt", DirectionDeMessage.ENTRANT, 2, 2, 0, 0, 0, 0, Optional.empty(),
                        Optional.empty(), Optional.of(AU)),
                new BilanDeFlux("Écho", DirectionDeMessage.ENTRANT, 1, 1, 0, 0, 0, 0, Optional.of(0L),
                        Optional.of(0L), Optional.of(DU.plusNanos(1_000))),
                new BilanDeFlux("iclsc", DirectionDeMessage.SORTANT, 4, 2, 1, 1, 1, 1, Optional.of(1_501L),
                        Optional.of(2_001L), Optional.of(DU.plusSeconds(6))));
        assertThat(messages().bilan(contexte, AU.plusSeconds(1), AU.plusSeconds(2))).isEmpty();
        assertThat(messages().bilan(ContexteAutorisation.systeme(ailleurs), DU, AU))
                .extracting(BilanDeFlux::flux, BilanDeFlux::rejetes, BilanDeFlux::delaiMoyenMs)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("adt", 1L, Optional.of(1_000L)));
    }

    // ---------------------------------------------------------------- statistiques à transmettre à I-CLSC

    /** Une occurrence de cet établissement, dont l'intervention planifiée suit un mode direct ou non. */
    private UUID occurrenceDeMode(IdentifiantEtablissement ici, boolean directe) {
        UUID occurrence = occurrence(ici, LocalDate.of(2026, 11, 10));
        UUID mode = uuidLu("select p.mode_valeur_id from intervention_planifiee p join occurrence_intervention o "
                + "on o.intervention_id = p.identifiant where o.identifiant = ?", occurrence);
        attribut(new IdentifiantValeur(mode), "direct", String.valueOf(directe));
        return occurrence;
    }

    /** Le service rendu de cette occurrence, pour cet usager. */
    private UUID rendu(IdentifiantEtablissement ici, UUID occurrence, IdentifiantUsager usager) {
        UUID rendu = UUID.randomUUID();
        jdbcDeLApplication().update("insert into service_rendu (identifiant, etablissement, usager_id, equipe_id, "
                        + "occurrence_id, intervention_id) select ?, etablissement, ?, equipe_id, identifiant, "
                        + "intervention_id from occurrence_intervention where identifiant = ?", id(rendu),
                usager == null ? null : id(usager.valeur()), id(occurrence));
        return rendu;
    }

    /** Ce qu'une version de service rendu dit : sa nature, son début, sa durée, son auteur et son mécanisme. */
    record Version(int numero, String nature, Instant debut, int duree, String auteur, String mecanisme,
                   IdentifiantValeur service, IdentifiantValeur modeDeRealisation) {

        static Version realisee(int numero, Instant debut, int duree, String auteur, IdentifiantValeur service) {
            return new Version(numero, "REALISE", debut, duree, auteur, "PAR_L_INTERVENANT", service, null);
        }

        Version nature(String autre) {
            boolean realisee = "REALISE".equals(autre) || "PARTIELLEMENT_REALISE".equals(autre);
            return new Version(numero, autre, realisee ? debut : null, duree, auteur, mecanisme, service,
                    modeDeRealisation);
        }

        Version mecanisme(String autre) {
            return new Version(numero, nature, debut, duree, auteur, autre, service, modeDeRealisation);
        }

        Version mode(IdentifiantValeur autre) {
            return new Version(numero, nature, debut, duree, auteur, mecanisme, service, autre);
        }
    }

    /** La version de ce service rendu, signée une heure après son début (ou {@code T0}); décidée si c'est dit. */
    private UUID version(IdentifiantEtablissement ici, UUID rendu, IdentifiantUsager usager, Version version,
                         Boolean approuvee) {
        UUID identifiant = UUID.randomUUID();
        boolean realisee = version.debut() != null;
        Instant signee = (realisee ? version.debut() : T0).plusSeconds(3600L * version.numero());
        jdbcDeLApplication().update("insert into service_rendu_version (identifiant, service_rendu_id, etablissement, "
                        + "usager_id, numero, statut_valeur_id, nature, service_valeur_id, debut, fin, duree_minutes, "
                        + "lieu, auteur, signee_a, mecanisme, motif_correction, mode_realisation_valeur_id) values (?, "
                        + "?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)", id(identifiant), id(rendu), ici.code(),
                usager == null ? null : id(usager.valeur()), version.numero(),
                id(valeur(ici, "statut-de-service-rendu").valeur()), version.nature(),
                id(version.service().valeur()), enBase(version.debut()),
                enBase(realisee ? version.debut().plusSeconds(60L * version.duree()) : null),
                realisee ? version.duree() : null, realisee ? "Domicile" : null, version.auteur(), enBase(signee),
                version.mecanisme(), version.numero() == 1 ? null : "Durée corrigée",
                version.modeDeRealisation() == null ? null : id(version.modeDeRealisation().valeur()));
        if (approuvee != null) {
            jdbcDeLApplication().update("insert into decision_correction_service (identifiant, version_id, "
                            + "etablissement, usager_id, approuvee, decidee_par, decidee_a, motif) values (?, ?, ?, ?, "
                            + "?, 'chef.equipe', ?, ?)", id(UUID.randomUUID()), id(identifiant), ici.code(),
                    usager == null ? null : id(usager.valeur()), approuvee, enBase(signee),
                    approuvee ? null : "Durée déjà juste");
        }
        return identifiant;
    }

    /** Un intervenant assigné à l'occurrence à cet instant; l'identifiant de sa participation. */
    private UUID assigne(IdentifiantEtablissement ici, UUID occurrence, UUID participation, String intervenant,
                         Instant le) {
        jdbcDeLApplication().update("insert into participant_occurrence (identifiant, occurrence_id, etablissement, "
                        + "usager_id, intervenant, assigne_par, assigne_a) values (?, ?, ?, null, ?, 'chef.equipe', ?)",
                id(participation), id(occurrence), ici.code(), intervenant, enBase(le));
        return participation;
    }

    private UUID assigne(IdentifiantEtablissement ici, UUID occurrence, String intervenant, Instant le) {
        return assigne(ici, occurrence, UUID.randomUUID(), intervenant, le);
    }

    private void retire(IdentifiantEtablissement ici, UUID occurrence, String intervenant) {
        jdbcDeLApplication().update("insert into retrait_participant (identifiant, occurrence_id, etablissement, "
                        + "usager_id, intervenant, remplacant, motif_valeur_id, retire_par, retire_a) values (?, ?, ?, "
                        + "null, ?, 'inf.autre', ?, 'chef.equipe', ?)", id(UUID.randomUUID()), id(occurrence),
                ici.code(), intervenant, id(valeur(ici, "motif-de-retrait").valeur()), enBase(T0));
    }

    private static FaitICLSC fait(String cle, FaitICLSC.Nature nature, UUID objet, Instant survenu, String service,
                                  FaitICLSC.TypeDIntervention type, String intervenant, String issue, int duree,
                                  String mode) {
        return new FaitICLSC(cle, nature, "ICLSC-77", objet, survenu, service, new FaitICLSC.Prestation(type,
                intervenant, issue, duree, mode));
    }

    @Test
    @DisplayName("I-CLSC : une statistique par version qui vaut et intervenant présent, au nom de l'auteur ou du premier "
            + "assigné (égalités départagées à l'identique); clés en minuscules; rangées par instant puis clé; une "
            + "réservation l'écarte, une seconde est refusée; rien d'ailleurs")
    default void statistiquesICLSC() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        IdentifiantUsager louise = new IdentifiantUsager(UUID.randomUUID());
        identifiantsSources(ici, louise, Map.of("ICLSC", "ICLSC-77"));
        IdentifiantUsager sansIdentifiant = new IdentifiantUsager(UUID.randomUUID());
        IdentifiantValeur sad = valeurCodee(ici, "service-offert", "SAD-EXT");
        IdentifiantValeur sadSansExterne = valeur(ici, "service-offert");
        IdentifiantValeur horsSad = valeur(ici, "service-offert");
        attribut(horsSad, "prestationSad", "false");
        IdentifiantValeur presentiel = valeurCodee(ici, "mode-de-realisation", "PRES");

        // A : l'auteur présent, un second assigné, un troisième retiré; corrigé une fois (approuvé), puis refusé.
        UUID occurrenceA = occurrenceDeMode(ici, true);
        UUID renduA = rendu(ici, occurrenceA, louise);
        assigne(ici, occurrenceA, "inf.roy", T0);
        UUID gagnon = assigne(ici, occurrenceA, "asss.gagnon", T0.plusSeconds(1));
        assigne(ici, occurrenceA, "x.retire", T0.plusSeconds(2));
        retire(ici, occurrenceA, "x.retire");
        UUID a1 = version(ici, renduA, louise, Version.realisee(1, T0, 41, "inf.roy", sad).mode(presentiel), null);
        UUID a2 = version(ici, renduA, louise, Version.realisee(2, T0.plusSeconds(60), 30, "inf.roy", sad)
                .nature("PARTIELLEMENT_REALISE"), true);
        version(ici, renduA, louise, Version.realisee(3, T0.plusSeconds(90), 10, "inf.roy", sad), false);
        // B : l'auteur absent; le premier assigné est le plus ancien (b.zed), non le premier par son nom (a.alpha).
        UUID occurrenceB = occurrenceDeMode(ici, false);
        UUID renduB = rendu(ici, occurrenceB, louise);
        assigne(ici, occurrenceB, "b.zed", T0);
        UUID alpha = assigne(ici, occurrenceB, "a.alpha", T0.plusSeconds(5));
        UUID b1 = version(ici, renduB, louise, Version.realisee(1, T0.plusSeconds(120), 20, "inf.absent",
                sadSansExterne), null);
        // C : l'auteur absent, deux assignés au même instant, départagés par la forme textuelle de leur participation.
        UUID occurrenceC = occurrenceDeMode(ici, true);
        UUID renduC = rendu(ici, occurrenceC, louise);
        List<UUID> egales = egalesAInverser();
        assigne(ici, occurrenceC, egales.get(1), "c.deux", T0);
        assigne(ici, occurrenceC, egales.get(0), "c.un", T0);
        UUID c1 = version(ici, renduC, louise, Version.realisee(1, T0.plusSeconds(180), 15, "inf.absent", sad), null);
        // Aucune statistique : hors SAD, non réalisé, personne d'assigné, usager sans identifiant I-CLSC, ailleurs.
        UUID occurrenceD = occurrenceDeMode(ici, true);
        assigne(ici, occurrenceD, "inf.roy", T0);
        version(ici, rendu(ici, occurrenceD, louise), louise, Version.realisee(1, T0, 5, "inf.roy", horsSad), null);
        UUID occurrenceE = occurrenceDeMode(ici, true);
        assigne(ici, occurrenceE, "inf.roy", T0);
        version(ici, rendu(ici, occurrenceE, louise), louise, Version.realisee(1, T0, 5, "inf.roy", sad)
                .nature("NON_REALISE"), null);
        version(ici, rendu(ici, occurrenceDeMode(ici, true), louise), louise,
                Version.realisee(1, T0, 5, "inf.roy", sad), null);
        UUID occurrenceG = occurrenceDeMode(ici, true);
        assigne(ici, occurrenceG, "inf.roy", T0);
        version(ici, rendu(ici, occurrenceG, sansIdentifiant), sansIdentifiant,
                Version.realisee(1, T0, 5, "inf.roy", sad), null);
        IdentifiantUsager voisine = new IdentifiantUsager(UUID.randomUUID());
        identifiantsSources(ailleurs, voisine, Map.of("ICLSC", "ICLSC-99"));
        UUID occurrenceAilleurs = occurrenceDeMode(ailleurs, true);
        assigne(ailleurs, occurrenceAilleurs, "inf.roy", T0);
        UUID ailleurs1 = version(ailleurs, rendu(ailleurs, occurrenceAilleurs, voisine), voisine,
                Version.realisee(1, T0, 5, "inf.roy", valeurCodee(ailleurs, "service-offert", "SAD-EXT")), null);

        String nonPrecise = FaitICLSC.Prestation.MODE_NON_PRECISE;
        FaitICLSC intervention = fait("SRV-VER:" + a1, FaitICLSC.Nature.INTERVENTION, renduA, T0, "SAD-EXT",
                FaitICLSC.TypeDIntervention.DIRECTE, "inf.roy", "REALISE", 41, "PRES");
        FaitICLSC interventionAPlusieurs = fait("SRV-PAR:" + gagnon + ":1", FaitICLSC.Nature.INTERVENTION, renduA, T0,
                "SAD-EXT", FaitICLSC.TypeDIntervention.DIRECTE, "asss.gagnon", "REALISE", 41, "PRES");
        FaitICLSC correction = fait("SRV-VER:" + a2, FaitICLSC.Nature.CORRECTION, renduA, T0.plusSeconds(60),
                "SAD-EXT", FaitICLSC.TypeDIntervention.DIRECTE, "inf.roy", "PARTIELLEMENT_REALISE", 30, nonPrecise);
        FaitICLSC correctionAPlusieurs = fait("SRV-PAR:" + gagnon + ":2", FaitICLSC.Nature.CORRECTION, renduA,
                T0.plusSeconds(60), "SAD-EXT", FaitICLSC.TypeDIntervention.DIRECTE, "asss.gagnon",
                "PARTIELLEMENT_REALISE", 30, nonPrecise);
        FaitICLSC premierAssigne = fait("SRV-VER:" + b1, FaitICLSC.Nature.INTERVENTION, renduB, T0.plusSeconds(120),
                code(sadSansExterne), FaitICLSC.TypeDIntervention.INDIRECTE, "b.zed", "REALISE", 20, nonPrecise);
        FaitICLSC secondAssigne = fait("SRV-PAR:" + alpha + ":1", FaitICLSC.Nature.INTERVENTION, renduB,
                T0.plusSeconds(120), code(sadSansExterne), FaitICLSC.TypeDIntervention.INDIRECTE, "a.alpha",
                "REALISE", 20, nonPrecise);
        FaitICLSC departage = fait("SRV-VER:" + c1, FaitICLSC.Nature.INTERVENTION, renduC, T0.plusSeconds(180),
                "SAD-EXT", FaitICLSC.TypeDIntervention.DIRECTE, "c.un", "REALISE", 15, nonPrecise);
        FaitICLSC departageAutre = fait("SRV-PAR:" + egales.get(1) + ":1", FaitICLSC.Nature.INTERVENTION, renduC,
                T0.plusSeconds(180), "SAD-EXT", FaitICLSC.TypeDIntervention.DIRECTE, "c.deux", "REALISE", 15,
                nonPrecise);

        assertThat(sources().enAttente(ici, 100)).containsExactly(interventionAPlusieurs, intervention,
                correctionAPlusieurs, correction, secondAssigne, premierAssigne, departageAutre, departage);
        assertThat(sources().enAttente(ici, 3)).containsExactly(interventionAPlusieurs, intervention,
                correctionAPlusieurs);

        UUID lot = messageDInterface(ici, "ICLSC");
        sources().reserver(ici, intervention, "CTRL-1", lot);
        sources().reserver(ici, correctionAPlusieurs, "CTRL-1", lot);
        assertThatThrownBy(() -> sources().reserver(ici, intervention, "CTRL-2", lot))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(sources().enAttente(ici, 100)).containsExactly(interventionAPlusieurs, correction, secondAssigne,
                premierAssigne, departageAutre, departage);
        assertThat(sources().enAttente(ailleurs, 100)).extracting(FaitICLSC::cle, FaitICLSC::identifiantICLSC)
                .containsExactly(org.assertj.core.groups.Tuple.tuple("SRV-VER:" + ailleurs1, "ICLSC-99"));
    }

    // ---------------------------------------------------------------- faits du rapprochement des factures

    /** Un compte rattaché au partenaire à cet instant, retiré à cet autre s'il est donné. */
    private void compteDuPartenaire(Partenaire partenaire, String compte, Instant rattache, Instant retire) {
        jdbcDeLApplication().update("insert into partenaire_compte (identifiant, partenaire_id, etablissement, compte, "
                        + "rattache_par, rattache_le, retire_par, retire_le, motif_retrait) values (?, ?, ?, ?, "
                        + "'pil.roy', ?, ?, ?, ?)", id(UUID.randomUUID()), id(partenaire.identifiant()),
                partenaire.etablissement().code(), compte, enBase(rattache), retire == null ? null : "pil.roy",
                enBase(retire), retire == null ? null : "Départ");
    }

    /** Un service déclaré par le partenaire sous ce mandat, rattaché à ce service rendu. */
    private void declareEtRattache(Partenaire partenaire, UUID mandat, IdentifiantUsager usager, UUID occurrence,
                                   UUID rendu) {
        UUID declare = UUID.randomUUID();
        jdbcDeLApplication().update("insert into service_declare_partenaire (identifiant, etablissement, mandat_id, "
                        + "partenaire_id, usager_id, rendu, duree_minutes, description, declare_par, declare_le) values "
                        + "(?, ?, ?, ?, ?, ?, 30, 'Aide au bain', 'eesad.julie', ?)", id(declare),
                partenaire.etablissement().code(), id(mandat), id(partenaire.identifiant()), id(usager.valeur()),
                LocalDate.of(2026, 11, 12), enBase(T0));
        jdbcDeLApplication().update("insert into service_declare_rattache (service_id, etablissement, usager_id, "
                        + "occurrence_id, service_rendu_id, rattache_le) values (?, ?, ?, ?, ?, ?)", id(declare),
                partenaire.etablissement().code(), id(usager.valeur()), id(occurrence), id(rendu), enBase(T0));
    }

    /** Une facture du partenaire, avec une ligne pour ce NAM, ce jour et ce code de service. */
    private void facture(Partenaire partenaire, String nam, LocalDate jour, String service) {
        UUID facture = UUID.randomUUID();
        jdbcDeLApplication().update("insert into facture_de_prestataire (identifiant, etablissement, partenaire_id, "
                        + "numero, du, au, recue_par, recue_le) values (?, ?, ?, ?, ?, ?, 'pil.roy', ?)", id(facture),
                partenaire.etablissement().code(), id(partenaire.identifiant()), "F-" + facture.toString()
                        .substring(0, 8), jour.withDayOfMonth(1), jour.withDayOfMonth(28), enBase(T0));
        jdbcDeLApplication().update("insert into ligne_de_facture (facture_id, rang, etablissement, nam, jour, service, "
                        + "quantite, montant_en_cents, montant_attendu, ecarts, unite) values (?, 1, ?, ?, ?, ?, ?, "
                        + "4500, null, '', 'HEURE')", id(facture), partenaire.etablissement().code(), nam, jour, service,
                new BigDecimal("1.50"));
    }

    /** Un service rendu à cet usager, sur une occurrence neuve, à l'identifiant rangé en tête selon son rang. */
    private UUID renduRange(IdentifiantEtablissement ici, IdentifiantUsager usager, int rang) {
        UUID occurrence = occurrence(ici, LocalDate.of(2026, 11, 10));
        // Le dernier groupe décroît quand le rang croît : l'ordre natif de SQL Server serait l'inverse du textuel.
        UUID rendu = UUID.fromString("%08x".formatted(rang) + UUID.randomUUID().toString().substring(8, 24)
                + "%012x".formatted(0xffffffffffffL - rang));
        jdbcDeLApplication().update("insert into service_rendu (identifiant, etablissement, usager_id, equipe_id, "
                        + "occurrence_id, intervention_id) select ?, etablissement, ?, equipe_id, identifiant, "
                        + "intervention_id from occurrence_intervention where identifiant = ?", id(rendu),
                id(usager.valeur()), id(occurrence));
        return rendu;
    }

    private UUID occurrenceDe(UUID rendu) {
        return uuidLu("select occurrence_id from service_rendu where identifiant = ?", rendu);
    }

    @Test
    @DisplayName("rapprochement : usagers par NAM, services par code et code externe, couvertures, mandats, services "
            + "réalisés à leur version en vigueur et qui les a rendus, dans la période (jour UTC), rangés à "
            + "l'identique; lignes déjà facturées; rien d'ailleurs")
    default void faitsDuRapprochement() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        IdentifiantValeur service = valeurCodee(ici, "service-offert", "SAD-EXT");
        Partenaire eesad = partenaireInscrit(ici, "EESAD Limoilou", service);
        EntenteDePartenariat entente = ententeInscrite(eesad, service);
        Partenaire autrePartenaire = partenaireInscrit(ici, "Autre", service);
        String namDeLouise = InterfacesEtEchangesDuContratJpa.namValide();
        String namDeMarc = InterfacesEtEchangesDuContratJpa.namValide();
        IdentifiantUsager louise = usager(ici, "Tremblay", namDeLouise);
        IdentifiantUsager marc = usager(ici, "Côté", namDeMarc);
        IdentifiantUsager horsListe = usager(ici, "Roy", InterfacesEtEchangesDuContratJpa.namValide());
        UUID mandat = mandatConfie(entente, louise, equipe(ici), 5).identifiant();
        compteDuPartenaire(eesad, "eesad.julie", T0.minusSeconds(86_400), null);
        compteDuPartenaire(eesad, "eesad.marc", T0.minusSeconds(86_400), null);
        compteDuPartenaire(eesad, "eesad.ancien", T0.minusSeconds(86_400), T0);
        Instant soir = Instant.parse("2026-11-10T23:30:00.250000Z");

        // 1 : rendu par un compte du partenaire, auteur de sa confirmation.
        UUID r1 = renduRange(ici, louise, 1);
        version(ici, r1, louise, Version.realisee(1, soir, 45, "eesad.julie", service)
                .mecanisme("PAR_LE_PARTENAIRE"), null);
        // 2 : corrigé (approuvé) puis corrigé encore (refusé) : la durée de la correction approuvée, rendu par un autre.
        UUID r2 = renduRange(ici, louise, 2);
        version(ici, r2, louise, Version.realisee(1, T0, 30, "inf.clsc", service), null);
        version(ici, r2, louise, Version.realisee(2, T0, 50, "inf.clsc", service), true);
        version(ici, r2, louise, Version.realisee(3, T0, 90, "inf.clsc", service).nature("NON_REALISE"), false);
        // 3 : la correction approuvée le dit non réalisé : aucun réalisé, pas de repli sur la première version.
        UUID r3 = renduRange(ici, louise, 3);
        version(ici, r3, louise, Version.realisee(1, T0, 30, "inf.clsc", service), null);
        version(ici, r3, louise, Version.realisee(2, T0, 30, "inf.clsc", service).nature("NON_REALISE"), true);
        // 4 : un compte du partenaire assigné à l'occurrence.
        UUID r4 = renduRange(ici, marc, 4);
        assigne(ici, occurrenceDe(r4), "eesad.marc", T0);
        version(ici, r4, marc, Version.realisee(1, T0, 20, "inf.x", service), null);
        // 5 : un compte du partenaire, mais sur un appel de confirmation : rendu par un autre.
        UUID r5 = renduRange(ici, marc, 5);
        version(ici, r5, marc, Version.realisee(1, T0, 25, "eesad.julie", service)
                .mecanisme("APPEL_DE_CONFIRMATION"), null);
        // 6 : la déclaration du partenaire y est rattachée.
        UUID r6 = renduRange(ici, louise, 6);
        declareEtRattache(eesad, mandat, louise, occurrenceDe(r6), r6);
        version(ici, r6, louise, Version.realisee(1, T0, 35, "inf.y", service), null);
        // 7 : un compte retiré avant la confirmation : rendu par un autre.
        UUID r7 = renduRange(ici, marc, 7);
        version(ici, r7, marc, Version.realisee(1, T0.plusSeconds(10), 15, "eesad.ancien", service), null);
        // Hors période (le 1er décembre à minuit UTC, la veille du 1er novembre), hors liste, ailleurs.
        version(ici, renduRange(ici, louise, 8), louise, Version.realisee(1, Instant.parse("2026-12-01T00:00:00Z"),
                10, "eesad.julie", service), null);
        version(ici, renduRange(ici, louise, 9), louise, Version.realisee(1,
                Instant.parse("2026-10-31T23:59:59.999999Z"), 10, "eesad.julie", service), null);
        version(ici, renduRange(ici, horsListe, 10), horsListe, Version.realisee(1, T0, 10, "eesad.julie", service),
                null);
        facture(eesad, namDeLouise, LocalDate.of(2026, 11, 10), "SAD-EXT");
        facture(autrePartenaire, namDeMarc, LocalDate.of(2026, 11, 11), "SAD-EXT");
        IdentifiantUsager voisine = usager(ailleurs, "Ailleurs", namDeLouise);
        IdentifiantValeur serviceAilleurs = valeurCodee(ailleurs, "service-offert", "SAD-EXT");
        version(ailleurs, renduRange(ailleurs, voisine, 11), voisine, Version.realisee(1, T0, 10, "eesad.julie",
                serviceAilleurs), null);

        FaitsDuPrestataire faits = sousLaPortee(FaitsDeFacturation.class, faitsDeFacturation()).faits(DocumentationCliniqueDuContratJpa.dans(ici),
                eesad.identifiant(), LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30),
                Set.of(namDeLouise, namDeMarc, "INCONNU"));

        assertThat(faits.usagers()).isEqualTo(Map.of(namDeLouise, louise, namDeMarc, marc));
        assertThat(faits.services()).isEqualTo(Map.of(code(service), service, "SAD-EXT", service));
        assertThat(faits.couvertures()).containsExactly(new FaitsDuPrestataire.Couverture(service,
                LocalDate.of(2026, 1, 1), Optional.empty()));
        assertThat(faits.autorisations()).containsExactly(new FaitsDuPrestataire.Autorisation(louise, service, DocumentationCliniqueDuContratJpa.a(5),
                Optional.empty()));
        LocalDate jour = LocalDate.of(2026, 11, 10);
        assertThat(faits.realises()).containsExactly(
                new FaitsDuPrestataire.Realise(louise, service, jour, Duration.ofMinutes(45),
                        FaitsDuPrestataire.RenduPar.LE_PRESTATAIRE),
                new FaitsDuPrestataire.Realise(louise, service, jour, Duration.ofMinutes(50),
                        FaitsDuPrestataire.RenduPar.UN_AUTRE),
                new FaitsDuPrestataire.Realise(marc, service, jour, Duration.ofMinutes(20),
                        FaitsDuPrestataire.RenduPar.LE_PRESTATAIRE),
                new FaitsDuPrestataire.Realise(marc, service, jour, Duration.ofMinutes(25),
                        FaitsDuPrestataire.RenduPar.UN_AUTRE),
                new FaitsDuPrestataire.Realise(louise, service, jour, Duration.ofMinutes(35),
                        FaitsDuPrestataire.RenduPar.LE_PRESTATAIRE),
                new FaitsDuPrestataire.Realise(marc, service, jour, Duration.ofMinutes(15),
                        FaitsDuPrestataire.RenduPar.UN_AUTRE));
        assertThat(faits.dejaFactures()).containsExactly(namDeLouise + "|2026-11-10|SAD-EXT");
        assertThat(sousLaPortee(ServicesConnus.class, servicesConnus()).codes(DocumentationCliniqueDuContratJpa.dans(ici)))
                .containsExactlyInAnyOrder(code(service), "SAD-EXT");

        FaitsDuPrestataire sansNam = sousLaPortee(FaitsDeFacturation.class, faitsDeFacturation()).faits(DocumentationCliniqueDuContratJpa.dans(ici),
                eesad.identifiant(), LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), Set.of());
        assertThat(sansNam.usagers()).isEmpty();
        assertThat(sansNam.realises()).isEmpty();
        FaitsDuPrestataire vuDAilleurs = sousLaPortee(FaitsDeFacturation.class, faitsDeFacturation()).faits(
                DocumentationCliniqueDuContratJpa.dans(ailleurs), eesad.identifiant(), LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30),
                Set.of(namDeLouise));
        assertThat(vuDAilleurs.usagers()).isEqualTo(Map.of(namDeLouise, voisine));
        assertThat(vuDAilleurs.couvertures()).isEmpty();
        assertThat(vuDAilleurs.autorisations()).isEmpty();
        assertThat(vuDAilleurs.realises()).as("les services de ses usagers, qu'aucun compte du partenaire n'y a rendus")
                .containsExactly(new FaitsDuPrestataire.Realise(voisine, serviceAilleurs, jour, Duration.ofMinutes(10),
                        FaitsDuPrestataire.RenduPar.UN_AUTRE));
        assertThat(vuDAilleurs.dejaFactures()).isEmpty();
    }
}
