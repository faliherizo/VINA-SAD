package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.objetconnecte.ConnecterUnAppareil;
import ca.vinaitsolution.telesoin.application.objetconnecte.ConsulterLeCatalogueDesAppareils;
import ca.vinaitsolution.telesoin.application.objetconnecte.RecevoirUneTrame;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.objetconnecte.CatalogueDesModeles;
import ca.vinaitsolution.telesoin.domain.objetconnecte.DecodeurDeTrames;
import ca.vinaitsolution.telesoin.domain.objetconnecte.LectureDecodee;
import ca.vinaitsolution.telesoin.domain.objetconnecte.FormatMessage;
import ca.vinaitsolution.telesoin.domain.objetconnecte.ProtocoleTransport;
import ca.vinaitsolution.telesoin.domain.parc.FamilleAppareil;
import ca.vinaitsolution.telesoin.domain.objetconnecte.DepotObjetsConnectes;
import ca.vinaitsolution.telesoin.domain.objetconnecte.ModeleAppareil;
import ca.vinaitsolution.telesoin.domain.objetconnecte.SimulateurDAppareil;
import ca.vinaitsolution.telesoin.domain.objetconnecte.TrameRecue;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * Objets connectés : catalogue, appairage, réception des trames et simulation (section 9 de l'avis).
 *
 * <p>Deux populations d'appelants se partagent ce contrôleur, et la distinction est structurante :
 *
 * <ul>
 *   <li>des <strong>intervenants</strong>, qui consultent le catalogue et apparient un appareil à un
 *       usager. Ils sont authentifiés et leurs actes sont journalisés ;</li>
 *   <li>des <strong>appareils</strong>, qui déposent une trame. Ils ne portent aucune identité
 *       d'utilisateur : l'usager est déduit de l'appairage, jamais fourni par l'appelant. Un
 *       appareil qui pourrait désigner son usager serait un appareil dont la compromission permet
 *       d'écrire au dossier de n'importe qui.</li>
 * </ul>
 */
@RestController
@RequestMapping("/api/objets-connectes")
public class ObjetConnecteController {

    private final ConnecterUnAppareil connecterUnAppareil;
    private final RecevoirUneTrame recevoirUneTrame;
    private final ConsulterLeCatalogueDesAppareils catalogue;
    private final FournisseurContexte fournisseurContexte;
    private final java.time.Clock horloge;
    /** Critère 1.2 (ADR-0123) : protocoles, formats, familles, paramètres et modes, dans la langue demandée. */
    private final LibellesDesValeurs valeurs;

    public ObjetConnecteController(ConnecterUnAppareil connecterUnAppareil,
                                   RecevoirUneTrame recevoirUneTrame,
                                   ConsulterLeCatalogueDesAppareils catalogue,
                                   FournisseurContexte fournisseurContexte,
                                   java.time.Clock horloge,
                                   LibellesDesValeurs valeurs) {
        this.connecterUnAppareil = connecterUnAppareil;
        this.recevoirUneTrame = recevoirUneTrame;
        this.catalogue = catalogue;
        this.fournisseurContexte = fournisseurContexte;
        this.horloge = horloge;
        this.valeurs = valeurs;
    }

    // ------------------------------------------------------------------ Charges utiles

    /** Fiche d'un modèle, telle que la section 9 de l'avis la demande. */
    public record VueModele(String code, String fabricant, String modele, String famille,
                            String libelleFamille, String statutCommercial,
                            String homologationSanteCanada, List<String> parametresRecueillis,
                            String precision, long frequenceHeures, String protocole,
                            String libelleProtocole, String format, String libelleFormat,
                            String connectivite, boolean exigeUnePasserelle,
                            boolean fonctionneHorsConnexion, int mesuresMemorisees,
                            long autonomieJours, String appariement, String consommables,
                            String installation, String entretien, String desinfection,
                            long dureeDeVieJours, String miseAJourMicrologiciel,
                            String cybersecurite, String optionSansTelephone,
                            boolean convientSansTelephone,
                            List<VueEtapeDeMiseEnService> miseEnService,
                            String contratDeDonnees) {
    }

    /** Une étape de la mise en service, telle qu'on la suit au domicile. */
    public record VueEtapeDeMiseEnService(int rang, String intitule, String detail) {
    }

    public record DemandeAppairage(@NotBlank String numeroDeSerie, @NotBlank String codeModele,
                                   @NotNull UUID usager) {
    }

    public record DemandeCloture(@NotBlank String motif) {
    }

    /**
     * Trame déposée par un appareil ou par une passerelle.
     *
     * <p>La charge binaire est transmise en hexadécimal : c'est ce qui se relit octet par octet
     * quand on cherche pourquoi une trame n'a pas été décodée, ce que le base64 interdit.
     */
    public record DemandeTrame(@NotBlank String numeroDeSerie, @NotBlank String codeModele,
                               String chargeHexadecimale, Map<String, String> champs,
                               Instant recueA) {
    }

    public record DemandeSimulation(@NotBlank String numeroDeSerie, @NotBlank String codeModele,
                                    @NotNull BigDecimal valeur, Instant priseA) {
    }

    public record VueTrameSimulee(String numeroDeSerie, String codeModele, String chargeHexadecimale,
                                  Map<String, String> champs, Instant recueA) {
    }

    // ------------------------------------------------------------------ Catalogue

    /**
     * Contrat d'intégration : ce qu'un fabricant ou un intégrateur doit connaître.
     *
     * <p>Engendré depuis les énumérations du domaine, jamais recopié dans une page : les
     * protocoles, les formats et les paramètres mesurables changent, et une documentation
     * recopiée devient fausse sans que rien ne le dise. Une adresse fausse fait perdre des heures
     * à qui la croit avant de soupçonner le document.
     *
     * <p>N'expose aucune donnée d'usager : c'est une carte de ce que la plateforme sait recevoir.
     */
    @GetMapping("/contrat-d-integration")
    public ContratDIntegration contratDIntegration(HttpServletRequest requete) {
        catalogue.exigerLaConsultation(contexte(requete));
        return new ContratDIntegration(
                java.util.Arrays.stream(ProtocoleTransport.values())
                        .map(protocole -> new VueProtocole(protocole.name(),
                                valeurs.libelle(protocole, protocole.libelle()),
                                protocole.exigeUnePasserelle()))
                        .toList(),
                java.util.Arrays.stream(FormatMessage.values())
                        .map(format -> new VueFormat(format.name(), valeurs.libelle(format, format.libelle())))
                        .toList(),
                java.util.Arrays.stream(FamilleAppareil.values())
                        .map(famille -> new VueFamille(famille.name(), valeurs.libelle(famille, famille.libelle()),
                                famille.parametresProduits().stream().map(Enum::name).toList()))
                        .toList(),
                java.util.Arrays.stream(Parametre.values())
                        .map(parametre -> new VueParametre(parametre.name(),
                                valeurs.libelle(parametre, parametre.libelle()),
                                parametre.uniteCanonique().symbole(), parametre.codeLoinc()))
                        .toList(),
                java.util.Arrays.stream(ModeCollecte.values())
                        .map(mode -> new VueModeCollecte(mode.name(), valeurs.libelle(mode, mode.libelle())))
                        .toList());
    }

    public record ContratDIntegration(List<VueProtocole> protocoles, List<VueFormat> formats,
                                      List<VueFamille> familles, List<VueParametre> parametres,
                                      List<VueModeCollecte> modesDeCollecte) {
    }

    public record VueProtocole(String code, String libelle, boolean exigeUnePasserelle) {
    }

    public record VueFormat(String code, String libelle) {
    }

    public record VueFamille(String code, String libelle, List<String> parametres) {
    }

    /** Le code LOINC accompagne le paramètre : c'est lui qui fait foi hors de la plateforme. */
    public record VueParametre(String code, String libelle, String unite, String codeLoinc) {
    }

    public record VueModeCollecte(String code, String libelle) {
    }

    @GetMapping("/modeles")
    public List<VueModele> catalogue(HttpServletRequest requete,
                                     @RequestParam(required = false) Boolean sansTelephone) {
        return catalogue.modeles(contexte(requete), Boolean.TRUE.equals(sansTelephone)).stream()
                .map(this::versVue).toList();
    }

    @GetMapping("/modeles/{code}")
    public VueModele modele(HttpServletRequest requete, @PathVariable String code) {
        return versVue(catalogue.modele(contexte(requete), code));
    }

    // ------------------------------------------------------------------ Appairage

    @GetMapping("/appairages")
    public Page<ConnecterUnAppareil.VueAppairage> appairages(
            HttpServletRequest requete,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer taille) {
        return connecterUnAppareil.lister(contexte(requete), Pagination.de(page, taille));
    }

    @GetMapping("/usagers/{identifiantUsager}/appairages")
    public List<ConnecterUnAppareil.VueAppairage> appairagesDeLUsager(
            HttpServletRequest requete, @PathVariable UUID identifiantUsager) {
        return connecterUnAppareil.appairagesDe(contexte(requete),
                new IdentifiantUsager(identifiantUsager));
    }

    @PostMapping("/appairages")
    @ResponseStatus(HttpStatus.CREATED)
    public EspaceUsagerController.Accuse appairer(HttpServletRequest requete,
                                                  @Valid @RequestBody DemandeAppairage demande) {
        connecterUnAppareil.appairer(contexte(requete), demande.numeroDeSerie(),
                demande.codeModele(), new IdentifiantUsager(demande.usager()));
        return new EspaceUsagerController.Accuse(demande.numeroDeSerie(),
                "Appareil connecté au dossier de l'usager.");
    }

    @PostMapping("/appairages/{numeroDeSerie}/cloture")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void clore(HttpServletRequest requete, @PathVariable String numeroDeSerie,
                      @Valid @RequestBody DemandeCloture demande) {
        connecterUnAppareil.clore(contexte(requete), numeroDeSerie, demande.motif());
    }

    // ------------------------------------------------------------------ Réception

    /**
     * Dépôt d'une trame par un appareil ou une passerelle.
     *
     * <p>Ouvert aux appelants authentifiés sans rôle applicatif — comme l'ingestion des mesures.
     * L'authentification d'appareil par certificat client relève du relais, en amont.
     */
    @PostMapping("/trames")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public RecevoirUneTrame.ResultatReception recevoir(@Valid @RequestBody DemandeTrame demande) {
        // L'instant de réception est celui du serveur, jamais celui annoncé par l'appareil : une
        // passerelle mal réglée décalerait sinon toutes ses trames, et l'écart entre prise et
        // réception — qui mesure la connectivité du domicile — perdrait son sens.
        return recevoirUneTrame.executer(versTrame(demande, horloge.instant()));
    }

    @GetMapping("/trames")
    public Page<DepotObjetsConnectes.TrameArchivee> trames(
            HttpServletRequest requete,
            @RequestParam(required = false) String numeroDeSerie,
            @RequestParam(required = false) Integer page,
            @RequestParam(required = false) Integer taille) {
        return connecterUnAppareil.trames(contexte(requete), numeroDeSerie, Pagination.de(page, taille));
    }

    // ------------------------------------------------------------------ Banc d'essai

    /**
     * Décode une trame sans la déposer : le banc d'essai.
     *
     * <p>Le dépôt réel exige un appairage actif, et c'est la règle qui protège le dossier — un
     * appareil ne nomme jamais la personne mesurée. Mais elle rend impossible ce qu'un magasinier
     * doit pourtant faire <strong>avant</strong> d'installer quoi que ce soit : vérifier qu'un
     * appareil parle une langue que la plateforme comprend.
     *
     * <p>Le banc répond à cette question-là, et à elle seule. Il ne consulte aucun appairage, ne
     * touche à aucun dossier et n'enregistre aucune mesure : il fait passer la charge par le
     * <strong>décodeur de production</strong> et rend ce qu'il en a compris. Un décodeur d'essai
     * distinct aurait pu réussir là où celui de production échoue, ce qui aurait fait de ce banc
     * une machine à rassurer.
     */
    @PostMapping("/banc-essai")
    public ResultatDeBanc bancDEssai(HttpServletRequest requete,
                                     @Valid @RequestBody DemandeDeBanc demande) {
        catalogue.exigerLaConsultation(contexte(requete));

        ModeleAppareil modele = CatalogueDesModeles.parCode(demande.codeModele())
                .orElseThrow(() -> new RegleMetierViolee("refus.infrastructure.web.modele-inconnu-catalogue",
                        "Modèle inconnu au catalogue : « {{demande}} »",
                        ParametreDeRefus.texte("demande", String.valueOf(demande.codeModele()))));

        TrameRecue trame;
        try {
            trame = new TrameRecue("BANC-ESSAI", demande.codeModele(), octets(demande.chargeHexadecimale()),
                    demande.champs() == null ? Map.of() : demande.champs(), horloge.instant());
        } catch (IllegalArgumentException erreur) {
            return ResultatDeBanc.enEchec(modele, libelleDuFormat(modele),
                    "Charge hexadécimale illisible : " + erreur.getMessage());
        }

        try {
            List<LectureDecodee> lectures = DecodeurDeTrames.decoder(modele, trame);
            if (lectures.isEmpty()) {
                return ResultatDeBanc.enEchec(modele, libelleDuFormat(modele),
                        "Le décodeur n'a rien trouvé : la charge est syntaxiquement lisible, mais "
                                + "ne porte aucune mesure exploitable pour ce modèle.");
            }
            return new ResultatDeBanc(true, modele.code(), modele.format().name(),
                    libelleDuFormat(modele), modele.protocole().name(),
                    lectures.stream().map(this::versVue).toList(), null);
        } catch (RuntimeException erreur) {
            // Le message du domaine est rendu tel quel : c'est lui qui dit ce qui cloche.
            return ResultatDeBanc.enEchec(modele, libelleDuFormat(modele), erreur.getMessage());
        }
    }

    public record DemandeDeBanc(@NotBlank String codeModele, String chargeHexadecimale,
                                Map<String, String> champs) {
    }

    /** Ce que la plateforme a compris — ou pourquoi elle n'a rien compris. */
    public record ResultatDeBanc(boolean decodee, String codeModele, String format,
                                 String libelleFormat, String protocole,
                                 List<VueLectureDecodee> lectures, String motifDEchec) {

        static ResultatDeBanc enEchec(ModeleAppareil modele, String libelleFormat, String motif) {
            return new ResultatDeBanc(false, modele.code(), modele.format().name(), libelleFormat,
                    modele.protocole().name(), List.of(), motif);
        }
    }

    public record VueLectureDecodee(String parametre, String libelleParametre, BigDecimal valeur,
                                    String unite, String codeLoinc, Instant priseA) {
    }

    private String libelleDuFormat(ModeleAppareil modele) {
        return valeurs.libelle(modele.format(), modele.format().libelle());
    }

    private VueLectureDecodee versVue(LectureDecodee lecture) {
        return new VueLectureDecodee(lecture.parametre().name(),
                valeurs.libelle(lecture.parametre(), lecture.parametre().libelle()),
                lecture.valeur(), lecture.parametre().uniteCanonique().symbole(),
                lecture.parametre().codeLoinc(), lecture.priseA());
    }

    private static byte[] octets(String hexadecimal) {
        if (hexadecimal == null || hexadecimal.isBlank()) {
            return new byte[0];
        }
        return HexFormat.of().parseHex(hexadecimal.replace(" ", "").trim());
    }

    // ------------------------------------------------------------------ Simulation

    /**
     * Fabrique la trame qu'émettrait l'appareil, sans la déposer.
     *
     * <p>Sert aux essais avant réception du matériel, à la démonstration sans appareil, et au
     * diagnostic d'un domicile silencieux — où l'on ignore si le défaut vient de l'appareil, du
     * réseau ou de la plateforme. La trame produite traverse ensuite le décodeur de production,
     * sans chemin réservé.
     */
    @PostMapping("/simulation")
    public VueTrameSimulee simuler(HttpServletRequest requete,
                                   @Valid @RequestBody DemandeSimulation demande) {
        ModeleAppareil modele = catalogue.modele(contexte(requete), demande.codeModele());

        Instant maintenant = horloge.instant();
        TrameRecue trame = SimulateurDAppareil.simuler(modele, demande.numeroDeSerie(),
                demande.valeur(),
                new SimulateurDAppareil.Horodatage(
                        demande.priseA() == null ? maintenant : demande.priseA(), maintenant));

        return new VueTrameSimulee(trame.numeroDeSerieAppareil(), trame.codeModele(),
                trame.estBinaire() ? HexFormat.of().withUpperCase().formatHex(trame.charge()) : null,
                trame.champs(), trame.recueA());
    }

    // ------------------------------------------------------------------ Outils

    private static TrameRecue versTrame(DemandeTrame demande, Instant recueA) {
        byte[] charge = null;
        if (demande.chargeHexadecimale() != null && !demande.chargeHexadecimale().isBlank()) {
            try {
                charge = HexFormat.of()
                        .parseHex(demande.chargeHexadecimale().replace(" ", "").trim());
            } catch (IllegalArgumentException hexadecimalInvalide) {
                throw new RegleMetierViolee("refus.infrastructure.web.charge-hexadecimal-valide-octet-ecrit-deux-caracteres",
                        "La charge n'est pas de l'hexadécimal valide : un octet s'écrit sur deux "
                                + "caractères, de 00 à FF.");
            }
        }
        return new TrameRecue(demande.numeroDeSerie(), demande.codeModele(), charge,
                demande.champs(), recueA);
    }

    private VueModele versVue(ModeleAppareil modele) {
        return new VueModele(
                modele.code(), modele.fabricant(), modele.modele(),
                modele.famille().name(), valeurs.libelle(modele.famille(), modele.famille().libelle()),
                valeurs.libelle(modele.statutCommercial(), modele.statutCommercial().libelle()),
                modele.homologationSanteCanada(),
                modele.parametresRecueillis().stream().map(Enum::name).toList(),
                modele.precision(), modele.frequenceDeCollecte().toHours(),
                modele.protocole().name(), valeurs.libelle(modele.protocole(), modele.protocole().libelle()),
                modele.format().name(), libelleDuFormat(modele),
                modele.connectivite(), modele.protocole().exigeUnePasserelle(),
                modele.fonctionneHorsConnexion(), modele.mesuresMemorisees(),
                modele.autonomie().toDays(), modele.appariement(), modele.consommables(),
                modele.installation(), modele.entretien(), modele.desinfection(),
                modele.dureeDeVie().toDays(), modele.miseAJourMicrologiciel(),
                modele.cybersecurite(), modele.optionSansTelephone(),
                modele.convientSansTelephone(),
                // La procédure est déduite du modèle, non recopiée : une marche à suivre rédigée à
                // côté dérive au premier changement de protocole, et l'on continue de suivre des
                // instructions qui ne correspondent plus à l'appareil.
                modele.miseEnService().stream()
                        .map(etape -> new VueEtapeDeMiseEnService(etape.rang(), etape.intitule(),
                                etape.detail()))
                        .toList(),
                modele.contratDeDonnees());
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
