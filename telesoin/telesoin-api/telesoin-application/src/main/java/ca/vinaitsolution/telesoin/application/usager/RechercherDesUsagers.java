package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.usager.AdresseDeLUsager;
import ca.vinaitsolution.telesoin.domain.usager.ContenuDeLaFiche;
import ca.vinaitsolution.telesoin.domain.usager.CriteresDeRecherche;
import ca.vinaitsolution.telesoin.domain.usager.DepotFichesUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import ca.vinaitsolution.telesoin.domain.usager.FicheUsager;
import ca.vinaitsolution.telesoin.domain.usager.Usager;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Recherche multicritère des usagers (critère 3.3 du Devis) : nom, prénom, date de naissance, NAM,
 * numéro de dossier, adresse et identifiant source, cumulés, paginée, dans l'établissement.
 *
 * <p>Ouverte à qui consulte le registre : c'est la même liste, mieux filtrée. Le résultat nomme assez
 * la personne pour la distinguer d'un homonyme — naissance, numéro de dossier, lieu de prestation — et
 * rien de plus : la fiche s'ouvre ensuite sous sa propre permission.
 */
public class RechercherDesUsagers {

    /** En deçà, la recherche nommerait la moitié du registre : les suggestions attendent trois caractères. */
    public static final int CARACTERES_MINIMUM = 3;

    /** Un sélecteur propose, il ne liste pas : dix au plus. */
    public static final int SUGGESTIONS_MAXIMUM = 10;

    private final DepotUsagers usagers;
    private final DepotFichesUsager fiches;

    public RechercherDesUsagers(DepotUsagers usagers, DepotFichesUsager fiches) {
        this.usagers = usagers;
        this.fiches = fiches;
    }

    /** Critères tels que l'écran les envoie : chacun facultatif, au moins un donné. */
    public record CommandeRecherche(String nom, String prenom, LocalDate dateDeNaissance, String nam,
                                    String numeroDeDossier, String adresse, String identifiantSource) {
    }

    /** Une personne trouvée; l'adresse est celle du lieu de prestation, à défaut la première. */
    public record VueResultat(String identifiant, String nomAffichage, String namFormate, LocalDate dateDeNaissance,
                              String numeroDeDossier, String adresse) {
    }

    @Journalise(ActeJournalise.CONSULTER_LE_REGISTRE_DES_USAGERS)
    public Page<VueResultat> rechercher(ContexteAutorisation contexte, CommandeRecherche commande,
                                        Pagination pagination) {
        contexte.exigerPermission("usager.usagers.consulter",
                Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        Page<IdentifiantUsager> trouves = fiches.rechercher(contexte, criteres(commande), pagination);
        Map<IdentifiantUsager, Usager> parIdentifiant = usagers.parIdentifiants(contexte, trouves.elements()).stream()
                .collect(Collectors.toMap(Usager::identifiant, Function.identity()));
        Map<IdentifiantUsager, ContenuDeLaFiche> contenus = fiches.deCes(contexte, trouves.elements()).stream()
                .collect(Collectors.toMap(FicheUsager::usager, FicheUsager::contenu));
        List<VueResultat> resultats = trouves.elements().stream().filter(parIdentifiant::containsKey)
                .map(usager -> vue(parIdentifiant.get(usager),
                        contenus.getOrDefault(usager, ContenuDeLaFiche.vide())))
                .toList();
        return new Page<>(resultats, trouves.numeroPage(), trouves.taillePage(), trouves.total());
    }

    /**
     * Les usagers proposés par un sélecteur dès trois caractères du nom (US-635, ADR-0239) : la même recherche, sous la
     * même permission et dans l'établissement, mais bornée à dix réponses. Le seuil est tenu ici, et non seulement à
     * l'écran : une adresse appelée à la main ne parcourt pas le registre lettre par lettre.
     */
    @Journalise(ActeJournalise.CONSULTER_LE_REGISTRE_DES_USAGERS)
    public List<VueResultat> suggerer(ContexteAutorisation contexte, String saisie) {
        contexte.exigerPermission("usager.usagers.consulter",
                Role.ROLE_TS_INSCRIPTION, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        String nom = saisie == null ? "" : saisie.strip();
        if (nom.length() < CARACTERES_MINIMUM) {
            return List.of();
        }
        return rechercher(contexte, new CommandeRecherche(nom, null, null, null, null, null, null),
                new Pagination(0, SUGGESTIONS_MAXIMUM)).elements();
    }

    private static CriteresDeRecherche criteres(CommandeRecherche commande) {
        return new CriteresDeRecherche(Optional.ofNullable(commande.nom()), Optional.ofNullable(commande.prenom()),
                Optional.ofNullable(commande.dateDeNaissance()), Optional.ofNullable(commande.nam()),
                Optional.ofNullable(commande.numeroDeDossier()), Optional.ofNullable(commande.adresse()),
                Optional.ofNullable(commande.identifiantSource()));
    }

    private static VueResultat vue(Usager usager, ContenuDeLaFiche contenu) {
        Optional<AdresseDeLUsager> adresse = contenu.lieuDePrestation().or(() -> contenu.adresses().stream().findFirst());
        return new VueResultat(usager.identifiant().toString(), usager.nomAffichage(), usager.nam().formate(),
                usager.dateDeNaissance(), contenu.numeroDeDossier().orElse(null),
                adresse.map(trouvee -> trouvee.adresseCivique() + ", " + trouvee.municipalite()).orElse(null));
    }
}
