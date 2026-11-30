package ca.vinaitsolution.telesoin.domain.demarrage;

import ca.vinaitsolution.telesoin.domain.demarrage.LigneControlee.SuiviDemande;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.partage.NumeroAssuranceMaladie;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.suivi.EpisodeSuivi;
import ca.vinaitsolution.telesoin.domain.suivi.ProtocoleDuSuivi;
import ca.vinaitsolution.telesoin.domain.usager.RapprochementUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Contrôle de qualité et rapprochement d'un fichier de démarrage, ligne par ligne (critère 19.13, ADR-0128).
 *
 * <p>Fonction sans écriture : la simulation et l'exécution l'appellent toutes deux, et l'exécution la rejoue au lieu de
 * croire la simulation — le registre a pu changer entre les deux.
 *
 * <p>Les contrôles, dans l'ordre où une ligne les subit :
 * <ol>
 *   <li>champs requis présents, NAM valide (objet valeur {@link NumeroAssuranceMaladie}), date de naissance au format
 *       AAAA-MM-JJ et non future;</li>
 *   <li>NAM unique dans le fichier : la seconde occurrence est refusée et nomme la première;</li>
 *   <li>suivi demandé complet — version et équipe — et désignant un protocole publié et une équipe active;</li>
 *   <li>rapprochement de l'identité avec le registre par {@link RapprochementUsager} : NOUVEAU, IDENTIQUE ou
 *       DIVERGENT. Une fiche divergente n'est jamais écrasée : elle est à trancher;</li>
 *   <li>suivi déjà ouvert : le même, il n'est pas rouvert; un autre, la ligne est à trancher; un dossier archivé ne
 *       reçoit aucun suivi.</li>
 * </ol>
 */
public final class ControleDuDemarrage {

    /**
     * Longueurs que le registre admet (Liquibase 017) : une fiche que l'import écrirait, le registre doit pouvoir la
     * relire et la modifier.
     */
    private static final Map<ColonneDeDemarrage, Integer> LONGUEURS = new EnumMap<>(Map.of(ColonneDeDemarrage.NOM, 120,
            ColonneDeDemarrage.PRENOM, 120, ColonneDeDemarrage.TELEPHONE, 40, ColonneDeDemarrage.COURRIEL, 254));

    private final ConnaissancesDuDemarrage connaissances;
    private final LocalDate aujourdhui;

    public ControleDuDemarrage(ConnaissancesDuDemarrage connaissances, LocalDate aujourdhui) {
        this.connaissances = connaissances;
        this.aujourdhui = aujourdhui;
    }

    public List<LigneControlee> controler(FichierDeDemarrage fichier) {
        Map<String, Integer> premieres = new HashMap<>();
        List<LigneControlee> controlees = new ArrayList<>();
        for (FichierDeDemarrage.Ligne ligne : fichier.lignes()) {
            controlees.add(controler(ligne, premieres));
        }
        return List.copyOf(controlees);
    }

    private LigneControlee controler(FichierDeDemarrage.Ligne ligne, Map<String, Integer> premieres) {
        Usager.Identite identite;
        try {
            identite = identite(ligne);
        } catch (RegleMetierViolee refus) {
            return LigneControlee.refusee(ligne.numero(), refus.getMessage());
        }
        // Le doublon se repère dès que l'identité est lisible : une personne deux fois dans l'extraction est une faute
        // de l'extraction, quelle que soit celle des deux lignes qui porte un suivi valable.
        Integer premiere = premieres.putIfAbsent(identite.nam().valeur(), ligne.numero());
        if (premiere != null) {
            return LigneControlee.refusee(ligne.numero(), new RegleMetierViolee("refus.domaine.demarrage.nam-en-double",
                    "Ce numéro d'assurance maladie figure déjà à la ligne {{ligne}} du fichier.",
                    ParametreDeRefus.nombre("ligne", premiere)).getMessage());
        }
        Optional<SuiviDemande> suivi;
        try {
            suivi = suiviDemande(ligne);
        } catch (RegleMetierViolee refus) {
            return LigneControlee.refusee(ligne.numero(), refus.getMessage());
        }
        return rapprocher(ligne.numero(), identite, suivi.orElse(null));
    }

    private LigneControlee rapprocher(int numero, Usager.Identite identite, SuiviDemande suivi) {
        Optional<Usager> local = connaissances.usager(identite.nam());
        RapprochementUsager rapprochement = RapprochementUsager.comparer(identite, local);
        if (rapprochement.demandeUnArbitrage()) {
            List<String> ecarts = rapprochement.ecarts().stream().filter(RapprochementUsager.Ecart::differe)
                    .map(RapprochementUsager.Ecart::champ).toList();
            return new LigneControlee(numero, IssueDeLigne.A_TRANCHER, IssueDuSuivi.AUCUN, identite, suivi,
                    local.orElseThrow().identifiant(), new RegleMetierViolee("refus.domaine.demarrage.fiche-divergente",
                    "La fiche du registre diffère du fichier : tranchez au registre avant de rejouer la ligne.")
                    .getMessage(), ecarts);
        }
        if (local.isEmpty()) {
            return new LigneControlee(numero, IssueDeLigne.NOUVEL_USAGER,
                    suivi == null ? IssueDuSuivi.AUCUN : IssueDuSuivi.OUVERTURE, identite, suivi, null, null, List.of());
        }
        return existant(numero, identite, suivi, local.get());
    }

    private LigneControlee existant(int numero, Usager.Identite identite, SuiviDemande suivi, Usager usager) {
        if (suivi == null) {
            return new LigneControlee(numero, IssueDeLigne.USAGER_EXISTANT, IssueDuSuivi.AUCUN, identite, null,
                    usager.identifiant(), null, List.of());
        }
        if (connaissances.estArchive(usager.identifiant())) {
            return new LigneControlee(numero, IssueDeLigne.REFUSEE, IssueDuSuivi.AUCUN, identite, suivi,
                    usager.identifiant(), new RegleMetierViolee("refus.domaine.demarrage.dossier-archive",
                    "Le dossier de cette personne est archivé : il est en lecture seule, aucun suivi ne s'y ouvre.")
                    .getMessage(), List.of());
        }
        Optional<EpisodeSuivi> ouvert = connaissances.suiviOuvert(usager.identifiant());
        if (ouvert.isEmpty()) {
            return new LigneControlee(numero, IssueDeLigne.USAGER_EXISTANT, IssueDuSuivi.OUVERTURE, identite, suivi,
                    usager.identifiant(), null, List.of());
        }
        if (estLeMeme(ouvert.get(), suivi)) {
            return new LigneControlee(numero, IssueDeLigne.USAGER_EXISTANT, IssueDuSuivi.DEJA_OUVERT, identite,
                    suivi, usager.identifiant(), null, List.of());
        }
        return new LigneControlee(numero, IssueDeLigne.A_TRANCHER, IssueDuSuivi.AUCUN, identite, suivi,
                usager.identifiant(), new RegleMetierViolee("refus.domaine.demarrage.autre-suivi-ouvert",
                "Un autre suivi est déjà ouvert pour cette personne : clôturez-le ou corrigez la ligne.").getMessage(),
                List.of());
    }

    private static boolean estLeMeme(EpisodeSuivi ouvert, SuiviDemande demande) {
        return ouvert.protocole().equals(demande.protocoleDuSuivi())
                && ouvert.equipeResponsable().filter(demande.equipe()::equals).isPresent();
    }

    private Usager.Identite identite(FichierDeDemarrage.Ligne ligne) {
        for (ColonneDeDemarrage colonne : ColonneDeDemarrage.values()) {
            if (colonne.estRequise() && ligne.valeur(colonne) == null) {
                throw new RegleMetierViolee("refus.domaine.demarrage.champ-requis-vide",
                        "Le champ requis « {{colonne}} » est vide.", ParametreDeRefus.texte("colonne", colonne.nom()));
            }
        }
        for (Map.Entry<ColonneDeDemarrage, Integer> limite : LONGUEURS.entrySet()) {
            String valeur = ligne.valeur(limite.getKey());
            if (valeur != null && valeur.length() > limite.getValue()) {
                throw new RegleMetierViolee("refus.domaine.demarrage.champ-trop-long",
                        "Le champ « {{colonne}} » dépasse {{maximum}} caractères.",
                        ParametreDeRefus.texte("colonne", limite.getKey().nom()),
                        ParametreDeRefus.nombre("maximum", limite.getValue()));
            }
        }
        return new Usager.Identite(new NumeroAssuranceMaladie(ligne.valeur(ColonneDeDemarrage.NAM)),
                ligne.valeur(ColonneDeDemarrage.NOM), ligne.valeur(ColonneDeDemarrage.PRENOM),
                dateDeNaissance(ligne.valeur(ColonneDeDemarrage.DATE_DE_NAISSANCE)),
                ligne.valeur(ColonneDeDemarrage.TELEPHONE), ligne.valeur(ColonneDeDemarrage.COURRIEL));
    }

    private LocalDate dateDeNaissance(String valeur) {
        LocalDate date;
        try {
            date = valeur.matches("\\d{4}-\\d{2}-\\d{2}") ? LocalDate.parse(valeur) : null;
        } catch (DateTimeException illisible) {
            date = null;
        }
        if (date == null) {
            throw new RegleMetierViolee("refus.domaine.demarrage.date-de-naissance-illisible",
                    "Date de naissance illisible : « {{valeur}} ». Attendu : AAAA-MM-JJ.",
                    ParametreDeRefus.texte("valeur", valeur));
        }
        if (date.isAfter(aujourdhui)) {
            throw new RegleMetierViolee("refus.domaine.demarrage.date-de-naissance-future",
                    "La date de naissance {{date}} est postérieure à aujourd'hui.", ParametreDeRefus.jour("date", date));
        }
        return date;
    }

    private Optional<SuiviDemande> suiviDemande(FichierDeDemarrage.Ligne ligne) {
        String protocole = ligne.valeur(ColonneDeDemarrage.PROTOCOLE);
        String version = ligne.valeur(ColonneDeDemarrage.VERSION_PROTOCOLE);
        String equipe = ligne.valeur(ColonneDeDemarrage.EQUIPE);
        if (protocole == null && version != null) {
            throw new RegleMetierViolee("refus.domaine.demarrage.suivi-sans-protocole",
                    "Une version est donnée sans protocole : le suivi demandé est incomplet.");
        }
        if (equipe == null) {
            if (protocole != null) {
                throw new RegleMetierViolee("refus.domaine.demarrage.suivi-incomplet",
                        "Un suivi demande la version de son protocole et son équipe responsable.");
            }
            return Optional.empty();
        }
        SuiviDemande demande = new SuiviDemande(protocole == null ? null : protocolePublie(protocole, version),
                equipe(equipe));
        if (!connaissances.equipeActive(demande.equipe())) {
            throw new RegleMetierViolee("refus.domaine.demarrage.equipe-inconnue",
                    "L'équipe « {{equipe}} » n'existe pas dans l'établissement, ou n'est plus active.",
                    ParametreDeRefus.texte("equipe", equipe));
        }
        return Optional.of(demande);
    }

    /** Le protocole d'un télésuivi demandé : sa version est donnée, et il est publié pour l'établissement. */
    private ProtocoleDuSuivi protocolePublie(String protocole, String version) {
        if (version == null) {
            throw new RegleMetierViolee("refus.domaine.demarrage.suivi-incomplet",
                    "Un suivi demande la version de son protocole et son équipe responsable.");
        }
        if (!connaissances.telesuiviOffert()) {
            throw new RegleMetierViolee("refus.domaine.demarrage.telesuivi-non-offert",
                    "La télésurveillance n'est pas offerte à l'établissement : la ligne ne peut demander un protocole. "
                            + "Retirez-le pour une prise en charge par l'équipe.");
        }
        ProtocoleDuSuivi demande = new ProtocoleDuSuivi(protocole, version(version));
        if (!connaissances.protocolePublie(demande.code(), demande.version())) {
            throw new RegleMetierViolee("refus.domaine.demarrage.protocole-non-publie",
                    "Le protocole « {{protocole}} » n'est pas publié en version {{version}} pour l'établissement.",
                    ParametreDeRefus.texte("protocole", protocole), ParametreDeRefus.nombre("version",
                    demande.version()));
        }
        return demande;
    }

    private static int version(String valeur) {
        if (valeur.matches("[1-9]\\d{0,5}")) {
            return Integer.parseInt(valeur);
        }
        throw new RegleMetierViolee("refus.domaine.demarrage.version-protocole-invalide",
                "La version du protocole est un entier positif : « {{valeur}} » ne l'est pas.",
                ParametreDeRefus.texte("valeur", valeur));
    }

    private static IdentifiantEquipe equipe(String valeur) {
        try {
            return new IdentifiantEquipe(UUID.fromString(valeur));
        } catch (IllegalArgumentException illisible) {
            throw new RegleMetierViolee("refus.domaine.demarrage.equipe-illisible",
                    "L'équipe responsable se désigne par son identifiant (UUID) : « {{valeur}} » n'en est pas un.",
                    ParametreDeRefus.texte("valeur", valeur));
        }
    }
}
