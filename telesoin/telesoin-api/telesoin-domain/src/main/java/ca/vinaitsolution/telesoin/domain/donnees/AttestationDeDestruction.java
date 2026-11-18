package ca.vinaitsolution.telesoin.domain.donnees;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * Attestation de destruction (annexe 10.23.06 C) ou, pour une destruction ciblée, compte rendu de
 * destruction (10.23.06 a), rédigé à partir du seul journal d'effacement.
 *
 * <p>Le document ne dit que ce qui a été fait. Sur les trois cases de l'annexe C, il coche « autre
 * mode » et le décrit; il laisse vide celle de l'effacement physique par réécriture, que
 * l'application ne fait pas. Une rubrique énumère ce que le traitement ne couvre pas — sauvegardes,
 * journaux d'infrastructure, clés, effacement cryptographique —, pour que personne ne signe en
 * croyant le contraire. Le sort des sessions ouvertes est repris du journal, tel qu'il a été
 * constaté. Les champs propres au signataire restent à remplir : seule une personne autorisée
 * désignée signe (10.23.06 b) iv)).
 */
public record AttestationDeDestruction(String titre, List<Rubrique> rubriques) {

    private static final DateTimeFormatter HORODATAGE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss z");
    private static final String A_REMPLIR = "………………………";

    /** Une section du document : son intitulé et ses lignes, dans l'ordre. */
    public record Rubrique(String titre, List<String> lignes) {

        public Rubrique {
            lignes = List.copyOf(lignes);
        }
    }

    public AttestationDeDestruction {
        if (titre == null || titre.isBlank() || rubriques == null || rubriques.isEmpty()) {
            throw new RegleMetierViolee("Une attestation porte un titre et des rubriques.");
        }
        rubriques = List.copyOf(rubriques);
    }

    /** Rédige le document d'un journal d'effacement, les heures lues au fuseau qu'il a inscrit. */
    public static AttestationDeDestruction de(String nomEtablissement, JournalDEffacement journal) {
        InstructionDeDestruction instruction = journal.instruction();
        boolean finDeContrat = instruction.termes().cible().toutLEtablissement();
        List<Rubrique> rubriques = new ArrayList<>();
        rubriques.add(instruction(nomEtablissement, instruction));
        rubriques.add(execution(journal));
        rubriques.add(modes());
        rubriques.add(effacees(journal.effacement()));
        rubriques.add(conservees(journal.effacement()));
        rubriques.add(nonCouvert());
        if (finDeContrat) {
            rubriques.add(declaration(nomEtablissement, instruction));
        }
        return new AttestationDeDestruction(finDeContrat
                ? "Attestation de destruction des renseignements (Contrat, annexe 10.23.06 C)"
                : "Compte rendu de destruction sur instruction de l'organisme (Contrat 10.23.06 a)", rubriques);
    }

    private static Rubrique instruction(String nomEtablissement, InstructionDeDestruction instruction) {
        TermesDeLInstruction termes = instruction.termes();
        List<String> lignes = new ArrayList<>(List.of(
                "Établissement : %s (%s)".formatted(nomEtablissement, instruction.consignation().etablissement().code()),
                "Portée : " + termes.cible().usager().map(usager -> "renseignements de l'usager " + usager)
                        .orElse("tous les renseignements de l'établissement (fin du contrat)"),
                "Instruction donnée pour l'organisme par : " + termes.donneePar(),
                "Date de l'instruction : " + termes.recueLe(),
                "Échéance : " + termes.echeance(),
                "Consignée par : %s, le %s".formatted(instruction.consignation().par(), instruction.consignation().a()),
                "Identifiant de l'instruction : " + instruction.consignation().identifiant()));
        instruction.finDuContrat().ifPresent(fin -> lignes.add(
                "Fin du contrat : %s (attestation due au plus tard le %s, 10.23.06 b) iv))".formatted(fin, termes.echeance())));
        return new Rubrique("Instruction", lignes);
    }

    private static Rubrique execution(JournalDEffacement journal) {
        Effacement effacement = journal.effacement();
        ZoneId fuseau = journal.fuseau();
        return new Rubrique("Exécution", List.of(
                "Exécutée par : " + journal.executeePar(),
                "Début : " + HORODATAGE.format(ZonedDateTime.ofInstant(effacement.debut(), fuseau)),
                "Fin : " + HORODATAGE.format(ZonedDateTime.ofInstant(effacement.fin(), fuseau)),
                "Durée : %d ms".formatted(Duration.between(effacement.debut(), effacement.fin()).toMillis()),
                "Système concerné : " + JournalDEffacement.SYSTEME,
                "Outil : traitement d'effacement de la plateforme Télésoin (PostgreSQL, SQL DELETE)",
                "Méthode : " + JournalDEffacement.METHODE,
                "Journal d'effacement conservé jusqu'au " + journal.conserverJusquAu()
                        + " au moins (annexe 10.23.06 A : 3 ans minimum)",
                "Sessions ouvertes par les comptes effacés : " + journal.sessions().constat()));
    }

    private static Rubrique modes() {
        return new Rubrique("Modes de destruction (annexe 10.23.06 C)", List.of(
                "[ ] par déchiquetage (renseignements sur support papier) : sans objet, la plateforme ne tient aucun support papier",
                "[ ] par destruction logique et effacement physique en utilisant un logiciel de réécriture : NON effectué par ce traitement",
                "[X] par un autre mode de destruction : suppression logique des lignes dans la base de données "
                        + "(support : base PostgreSQL de production), voir « Méthode »"));
    }

    private static Rubrique effacees(Effacement effacement) {
        List<String> lignes = new ArrayList<>();
        lignes.add("%d ligne(s) effacée(s) dans %d table(s); recomptage après effacement : 0 ligne restante."
                .formatted(effacement.lignesEffacees(), effacement.operations().size()));
        effacement.operations().forEach(operation -> lignes.add("%s : %d ligne(s), empreinte SHA-256 %s, restantes %d"
                .formatted(operation.table(), operation.lignes(), operation.empreinte(), operation.restantes())));
        return new Rubrique("Données effacées", lignes);
    }

    private static Rubrique conservees(Effacement effacement) {
        List<String> lignes = new ArrayList<>();
        effacement.conservations().forEach(conservation -> lignes.add(conservation.table() + " : " + conservation.motif()));
        if (lignes.isEmpty()) {
            lignes.add("Aucune table de la portée n'a été conservée.");
        }
        return new Rubrique("Données conservées, et pourquoi", lignes);
    }

    private static Rubrique nonCouvert() {
        return new Rubrique("Hors de ce traitement (annexe 10.23.06 A) — à traiter et attester séparément", List.of(
                "Sauvegardes, journaux de transactions (WAL) et répliques de la base : non touchés par ce traitement.",
                "Espace libéré dans les fichiers de la base : non réécrit; aucun effacement NIST SP 800-88 n'a été fait.",
                "Effacement cryptographique (ADR-0015) : NON effectué. Aucune clé de chiffrement propre à "
                        + "l'établissement n'existe; rien n'a été remplacé ni détruit.",
                "Connexions temps réel (WebSocket) déjà établies et jetons d'accès média déjà émis : non révoqués; "
                        + "ils cessent à leur fermeture ou à leur expiration.",
                "Journaux d'infrastructure (serveur d'application, mandataire, conteneurs) et environnements de préproduction : non touchés.",
                "Caches hors de la base (navigateurs, appareils mobiles), messagerie, outils de partage et billetterie : non touchés.",
                "Fichiers hors de la base : la plateforme ne garde aucun paquet d'export; les photos de profil sont en base et suivent leur table."));
    }

    private static Rubrique declaration(String nomEtablissement, InstructionDeDestruction instruction) {
        return new Rubrique("Déclaration (à compléter et signer par la personne autorisée désignée)", List.of(
                "Date : " + A_REMPLIR,
                "Je, soussigné(e), %s (prénom et nom de l'employé(e)) exerçant mes fonctions au sein de %s, dont le "
                        .formatted(A_REMPLIR, A_REMPLIR)
                        + "bureau principal est situé à l'adresse %s, déclare solennellement que je suis dûment ".formatted(A_REMPLIR)
                        + "autorisé(e) pour certifier que les renseignements communiqués par l'ORGANISME PUBLIC (%s) "
                        .formatted(nomEtablissement)
                        + "dans le cadre du projet octroyé à %s (nom du fournisseur) et qui prend fin le %s ont été "
                        .formatted(A_REMPLIR, instruction.finDuContrat().orElseThrow())
                        + "détruits selon le mode coché ci-dessus, dans la portée décrite par le présent document.",
                "Signature de l'employé(e) : " + A_REMPLIR));
    }
}
