package ca.vinaitsolution.telesoin.infrastructure.donnees;

import ca.vinaitsolution.telesoin.domain.donnees.Conservation;
import ca.vinaitsolution.telesoin.domain.donnees.PorteeDeLaDestruction;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Ce qu'une destruction efface, table par table, et ce qu'elle laisse — avec le motif de chaque
 * table laissée, inscrit au journal d'effacement (FONC-S06, FONC-S07; Contrat 10.23.06).
 *
 * <p><strong>Au terme du contrat</strong> (portée ETABLISSEMENT), la destruction couvre exactement
 * le périmètre de l'export complet ({@link PerimetreDeLExport}) : ce que l'organisme a pu emporter est
 * ce qui disparaît, tables filles comprises, et une table ajoutée demain y entre sans que personne ait
 * à s'en souvenir. S'y ajoutent les secrets d'authentification, que l'export laisse mais que la
 * destruction n'épargne pas (annexe 10.23.06 A : « clés d'API ou autres secrets »). N'en sont retirées
 * que les lignes communes à tous les établissements, et les quelques tables énumérées ici, chacune
 * avec son motif. Une table que rien ne classe fait refuser la destruction.
 *
 * <p><strong>En cours de contrat</strong> (portée USAGER), la destruction efface les lignes de
 * l'usager — chaque table qui porte {@code usager_id}, son dossier, son compte et ce qui en dépend
 * par clé étrangère ou par rattachement déclaré. Toute table qui nomme un usager doit être classée,
 * effacée ou conservée avec son motif : la destruction est refusée sinon.
 *
 * <p><strong>Pour des pièces jointes</strong> (portée PIECES_JOINTES, ADR-0091), la destruction efface les seules
 * pièces que l'instruction nomme ({@code piece_visee_par_destruction}), leurs retraits, leurs partages aux
 * partenaires et ce qui en dépend par clé étrangère; rien d'autre du dossier. La base vérifie elle-même que
 * chaque ligne effacée appartient à une pièce nommée.
 *
 * <p>Le cloisonnement tient au filtre de chaque table, toujours ancré sur l'établissement — y compris
 * pour l'usager, dont l'identifiant ne suffit pas : il faut qu'il soit de l'établissement visé.
 */
public class PerimetreDeLaDestruction {

    static final String CONSERVATION_DES_PREUVES = "Instruction de l'organisme et journal d'effacement, preuves de "
            + "la destruction, conservés au moins 3 ans (annexe 10.23.06 A); ils ne contiennent que des noms de "
            + "tables, des nombres de lignes, des empreintes et l'identité des intervenants.";

    static final String CONSERVATION_DE_L_EPURATION = "Gels et propositions d'épuration du calendrier de "
            + "conservation (Devis 16.19, ADR-0036) : preuves de la décision de conserver ou de détruire, en ajout "
            + "seul; ils ne portent que l'identifiant technique de l'usager, des dates et des motifs. Ils sont "
            + "effacés avec l'établissement au terme du contrat.";

    private static final Map<String, String> CONSERVEES_A_LA_FIN_DU_CONTRAT = Map.of(
            "etablissement", "Registre des établissements : code, nom et état (clôturé), sans renseignement personnel; "
                    + "ancre du journal d'effacement et de l'attestation.",
            "contrat_etablissement", "Contrat de licence (dates, lot, options, plafond) : engagement du fournisseur, "
                    + "sans renseignement personnel; donne la fin du contrat dont court le délai de 60 jours.",
            "instruction_destruction", CONSERVATION_DES_PREUVES,
            "piece_visee_par_destruction", CONSERVATION_DES_PREUVES,
            "journal_effacement", CONSERVATION_DES_PREUVES,
            "journal_effacement_table", CONSERVATION_DES_PREUVES,
            "registre_des_cles", "Registre du cycle de vie des clés (ADR-0060) : identifiants de version au coffre, "
                    + "comptes, instants et motifs, sans aucune clé; preuve de l'effacement cryptographique qui suit "
                    + "l'effacement des données.");

    private static final String SESSIONS = "Sessions HTTP partagées (ADR-0049) : éphémères, expirées au plus tard après 8 h "
            + "d'inactivité et effacées dans la minute; un compte détruit ne peut plus rien faire de la sienne, "
            + "FiltreSessionEnVigueur la ferme à la requête suivante.";

    private static final Map<String, String> HORS_DES_DONNEES = Map.ofEntries(
            Map.entry("databasechangelog", "Historique technique des migrations du schéma, commun à la plateforme."),
            Map.entry("databasechangeloglock", "Verrou technique des migrations."),
            Map.entry("modele_parametrage", "Modèle de paramétrage de l'exploitation, sans renseignement personnel; son application "
                    + "à l'établissement (rapport_application_modele) est effacée."),
            Map.entry("spring_session", SESSIONS),
            Map.entry("spring_session_attributes", SESSIONS),
            Map.entry("verrou_ordonnanceur", "Verrou des tâches planifiées de la plateforme (ADR-0049) : un nom de tâche, des "
                    + "instants et un nom d'hôte, sans renseignement personnel."),
            Map.entry("presence_temps_reel", "Présence temps réel partagée (ADR-0191) : une ligne par connexion ouverte, "
                    + "effacée à la déconnexion et au plus 60 s après l'arrêt de son instance; la session d'un compte "
                    + "détruit étant fermée, ses connexions tombent avec elle."),
            Map.entry("compteur_de_debit", "Compteurs de quotas (ADR-0049) : empreintes de clients, jamais en clair, et nombres "
                    + "de requêtes; chaque fenêtre est effacée dans la minute qui suit sa fin."),
            Map.entry("echec_du_flux_analytique", "Échecs récents du flux analytique (ADR-0210) : empreintes de comptes "
                    + "de lecture, jamais en clair, et instants; rien n'y survit aux quinze minutes du frein."),
            Map.entry("empreinte_d_environnement", "Empreinte d'environnement de la base de la plateforme (Devis 16.12, "
                    + "ADR-0086) : nature et identifiant de la base, sans renseignement personnel."),
            Map.entry("secret_de_pseudonymisation", "Sel des pseudonymes des vues analytiques (ADR-0098), commun à la "
                    + "plateforme, sans renseignement personnel; les comptes de lecture de l'établissement sont "
                    + "effacés avec lui (acces_analytique)."),
            Map.entry("fenetre_de_travaux", "Fenêtres de travaux planifiés de la plateforme (Devis 14.8, 17.1; ADR-0187) : "
                    + "environnement, plage, motif et comptes d'exploitation, sans renseignement personnel ni donnée de "
                    + "l'établissement; sa portée et les avis adressés à l'établissement sont effacés."),
            Map.entry("jour_ferie", "Jours fériés du contrat (Devis 14.1, 14.8; ADR-0192) : un jour, ses libellés et le "
                    + "compte d'exploitation qui l'a inscrit, communs à la plateforme, sans renseignement personnel ni donnée "
                    + "de l'établissement."),
            Map.entry("signal_d_alerte", "Registre des incidents d'exploitation de la plateforme (ADR-0100) : une alerte vise "
                    + "une instance, la base ou une sonde, jamais un établissement ni une personne."),
            Map.entry("tentative_sur_compte_inconnu", "Registre d'exploitation des tentatives sur un compte inconnu (US-474) : "
                    + "une empreinte d'identifiant, jamais l'identifiant, sans établissement à qui l'imputer."),
            Map.entry("cle_des_tentatives", "Clé des empreintes des tentatives sur compte inconnu, commune à la plateforme."),
            Map.entry("compteur_de_billets", "Compteur des numéros de demandes de soutien de la plateforme (ADR-0105) : une année et "
                    + "un nombre, sans renseignement personnel; les demandes de l'établissement sont effacées."));

    private static final String COMMUNE = "Référentiel commun à tous les établissements, sans ligne propre à celui-ci.";

    /*
     * Les codes possédés par d'autres établissements sont lus avant l'effacement, sous le contournement de la
     * vérification d'unicité (CodesDesAutresEtablissements, ADR-0090, ADR-0229) : sous le cloisonnement, une sous-requête ne
     * les verrait pas, et la destruction effacerait les règles d'un autre établissement qui partage le code. Ils se
     * lient comme une liste, jamais vide.
     *
     * Lignes que l'établissement possède seul, dans les tables qu'il partage avec le catalogue commun :
     * l'export emporte aussi les lignes communes, la destruction ne les touche pas.
     */
    private static final String PROTOCOLE_EN_PROPRE = "\"code_protocole\" in (select \"code\" from \"protocole_version\" "
            + "where \"etablissement\" = :etablissement union select \"code\" from \"protocole_brouillon\" where "
            + "\"etablissement\" = :etablissement) and \"code_protocole\" not in (:protocolesDAutresEtablissements)";
    private static final Map<String, String> PROPRES_A_L_ETABLISSEMENT = Map.of(
            "questionnaire_version", "\"etablissement\" = :etablissement",
            "regle_alerte", PROTOCOLE_EN_PROPRE,
            "questionnaire_protocole", PROTOCOLE_EN_PROPRE);

    private static final Map<String, String> CONSERVEES_POUR_UN_USAGER = Map.of(
            "journal_utilisation", "Journal d'utilisation scellé par chaînage d'empreintes (FONC-S02) : en retirer les "
                    + "entrées d'un usager romprait la chaîne de tout l'établissement et effacerait la trace des accès à "
                    + "son dossier, que l'organisme doit pouvoir vérifier (obligations de conservation réservées par "
                    + "10.23.06 a). Une entrée ne porte que l'identifiant technique de l'usager, l'acte et l'auteur; le "
                    + "journal est effacé avec l'établissement au terme du contrat.",
            "appareil", "Inventaire du parc de l'établissement : l'appareil n'est pas un renseignement de l'usager. "
                    + "Seul l'identifiant technique de son dernier porteur y demeure, sans plus rien à quoi le relier.",
            "instruction_destruction", CONSERVATION_DES_PREUVES,
            "piece_visee_par_destruction", CONSERVATION_DES_PREUVES,
            "gel_de_conservation", CONSERVATION_DE_L_EPURATION,
            "element_d_epuration", CONSERVATION_DE_L_EPURATION);

    /** Rattachements sans clé étrangère déclarée en base, mais qui suivent un compte. */
    static final List<Relation> RATTACHEMENTS_AUX_COMPTES = List.of(
            new Relation("compte_role", "compte", "compte_utilisateur", "identifiant"),
            new Relation("attribution_role", "compte", "compte_utilisateur", "identifiant"),
            new Relation("profil_utilisateur", "identifiant_utilisateur", "compte_utilisateur", "identifiant"),
            // ADR-0034 : une vue de rapport appartient au compte de son auteur, et part avec lui — partagée
            // ou non, elle n'est que des paramètres, que personne d'autre ne peut modifier.
            new Relation("vue_de_rapport", "proprietaire", "compte_utilisateur", "identifiant"));

    /*
     * ADR-0091 : les pièces que nomme l'instruction exécutée, de l'usager et de l'établissement visés; l'identifiant
     * de l'instruction est celui que la transaction annonce à la base, lié comme un UUID dans la forme du SGBD.
     */
    private static final String PIECES_NOMMEES = "(select \"piece_id\" from \"piece_visee_par_destruction\" where "
            + "\"instruction\" = :instructionId and \"etablissement\" = :etablissement and \"usager\" = :usager)";

    private static final Pattern COLONNE_D_USAGER = Pattern.compile("usager(_id|_courant)?");
    private static final Pattern TABLE_CITEE = Pattern.compile("\"([a-z0-9_]+)\"");

    /** Une colonne qui en désigne une autre, déclarée en base ou rattachée ici. */
    public record Relation(String table, String colonne, String tableParente, String colonneParente) {
    }

    /** Une table à effacer et la sélection, cloisonnée, des lignes visées. */
    public record TableAEffacer(String nom, String filtre) {

        /** Tables que la sélection lit : elles doivent encore exister quand celle-ci s'efface. */
        Set<String> tablesLues() {
            return TABLE_CITEE.matcher(filtre).results().map(trouvee -> trouvee.group(1))
                    .filter(table -> !table.equals(nom)).collect(Collectors.toSet());
        }
    }

    /** Les tables effacées, par ordre alphabétique, et les tables laissées avec leur motif. */
    public record Plan(List<TableAEffacer> effacees, List<Conservation> conservees) {
    }

    /**
     * Le plan d'une destruction.
     *
     * @throws IllegalStateException si une table du schéma (fin de contrat), ou une table qui nomme un
     *                               usager (destruction ciblée), n'est ni effacée ni conservée
     */
    public Plan planifier(PorteeDeLaDestruction portee, List<TableDuSchema> schema, List<Relation> relations) {
        Map<String, String> filtres = new TreeMap<>();
        Map<String, String> conservees = new TreeMap<>();
        if (portee == PorteeDeLaDestruction.ETABLISSEMENT) {
            racinesDeLEtablissement(schema, filtres, conservees);
        } else if (portee == PorteeDeLaDestruction.PIECES_JOINTES) {
            racinesDesPieces(schema, filtres);
        } else {
            racinesDeLUsager(schema, filtres, conservees);
        }
        propager(schema, relations, filtres, conservees.keySet());
        exigerToutClasse(portee, schema, filtres, conservees);
        return new Plan(filtres.entrySet().stream().map(table -> new TableAEffacer(table.getKey(), table.getValue())).toList(),
                conservees.entrySet().stream().map(table -> new Conservation(table.getKey(), table.getValue())).toList());
    }

    private static void racinesDeLEtablissement(List<TableDuSchema> schema, Map<String, String> filtres,
                                                Map<String, String> conservees) {
        PerimetreDeLExport export = new PerimetreDeLExport();
        for (PerimetreDeLExport.TableExportee table : export.selectionner(schema)) {
            String nom = table.table().nom();
            if (CONSERVEES_A_LA_FIN_DU_CONTRAT.containsKey(nom)) {
                conservees.put(nom, CONSERVEES_A_LA_FIN_DU_CONTRAT.get(nom));
            } else if (PerimetreDeLExport.DE_L_ETABLISSEMENT.equals(table.portee())) {
                filtres.put(nom, table.filtre());
            } else if (PerimetreDeLExport.COMMUNE.equals(table.portee())) {
                conservees.put(nom, COMMUNE);
            } else if (PROPRES_A_L_ETABLISSEMENT.containsKey(nom)) {
                filtres.put(nom, PROPRES_A_L_ETABLISSEMENT.get(nom));
            }
        }
        // Sans égard à la casse : tables techniques en majuscules sur SQL Server (ADR-0229).
        schema.stream().map(TableDuSchema::nom).forEach(nom -> {
            String motif = HORS_DES_DONNEES.get(nom.toLowerCase(Locale.ROOT));
            if (motif != null) {
                conservees.put(nom, motif);
            }
        });
    }

    private static void racinesDeLUsager(List<TableDuSchema> schema, Map<String, String> filtres,
                                         Map<String, String> conservees) {
        Set<String> presentes = schema.stream().map(TableDuSchema::nom).collect(Collectors.toSet());
        CONSERVEES_POUR_UN_USAGER.forEach((nom, motif) -> {
            if (presentes.contains(nom)) {
                conservees.put(nom, motif);
            }
        });
        filtres.put("usager", "\"identifiant\" = :usager and \"etablissement\" = :etablissement");
        filtres.put("compte_utilisateur", "\"identifiant_metier\" = :usagerTexte and \"etablissement\" = :etablissement");
        schema.stream().filter(table -> table.aLaColonne("usager_id") && !conservees.containsKey(table.nom()))
                .forEach(table -> filtres.put(table.nom(), table.aLaColonne("etablissement")
                        ? "\"usager_id\" = :usager and \"etablissement\" = :etablissement"
                        : "\"usager_id\" = :usager and \"usager_id\" in (select \"identifiant\" from \"usager\" "
                                + "where \"etablissement\" = :etablissement)"));
    }

    private static void racinesDesPieces(List<TableDuSchema> schema, Map<String, String> filtres) {
        Set<String> presentes = schema.stream().map(TableDuSchema::nom).collect(Collectors.toSet());
        String deLUsager = " and \"etablissement\" = :etablissement and \"usager_id\" = :usager";
        filtres.put("piece_jointe", "\"identifiant\" in " + PIECES_NOMMEES + deLUsager);
        if (presentes.contains("partage_piece_partenaire")) {
            filtres.put("partage_piece_partenaire", "\"piece_id\" in " + PIECES_NOMMEES + deLUsager);
        }
    }

    /** Une table qui désigne une ligne effacée est effacée avec elle, jusqu'à ce que plus rien ne change. */
    private static void propager(List<TableDuSchema> schema, List<Relation> relations, Map<String, String> filtres,
                                 Set<String> conservees) {
        Set<String> presentes = schema.stream().map(TableDuSchema::nom).collect(Collectors.toSet());
        List<Relation> toutes = new ArrayList<>(relations);
        toutes.addAll(RATTACHEMENTS_AUX_COMPTES);
        boolean etendu = true;
        while (etendu) {
            etendu = false;
            for (Relation relation : toutes) {
                if (filtres.containsKey(relation.tableParente()) && presentes.contains(relation.table())
                        && !filtres.containsKey(relation.table()) && !conservees.contains(relation.table())) {
                    filtres.put(relation.table(), cite(relation.colonne()) + " in (select " + cite(relation.colonneParente())
                            + " from " + cite(relation.tableParente()) + " where " + filtres.get(relation.tableParente()) + ")");
                    etendu = true;
                }
            }
        }
    }

    private static void exigerToutClasse(PorteeDeLaDestruction portee, List<TableDuSchema> schema,
                                         Map<String, String> filtres, Map<String, String> conservees) {
        List<String> nonClassees = schema.stream()
                .filter(table -> portee == PorteeDeLaDestruction.ETABLISSEMENT
                        || portee == PorteeDeLaDestruction.USAGER && nommeUnUsager(table))
                .map(TableDuSchema::nom)
                .filter(nom -> !filtres.containsKey(nom) && !conservees.containsKey(nom))
                .sorted().toList();
        if (!nonClassees.isEmpty()) {
            throw new IllegalStateException("Tables ni effacées ni conservées par la destruction (" + portee + ") : "
                    + String.join(", ", nonClassees));
        }
    }

    private static boolean nommeUnUsager(TableDuSchema table) {
        return table.colonnes().stream().anyMatch(colonne -> COLONNE_D_USAGER.matcher(colonne.nom()).matches());
    }

    private static String cite(String identifiant) {
        return '"' + identifiant.replace("\"", "\"\"") + '"';
    }
}
