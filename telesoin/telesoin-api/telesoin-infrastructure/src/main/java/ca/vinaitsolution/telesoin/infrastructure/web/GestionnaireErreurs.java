package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.domain.interfacage.IndexPatientIndisponible;
import ca.vinaitsolution.telesoin.application.identite.TropDeTentatives;
import ca.vinaitsolution.telesoin.domain.assistance.AssistanceIndisponible;
import ca.vinaitsolution.telesoin.domain.assistance.GuideIndisponible;
import ca.vinaitsolution.telesoin.domain.interpretation.InterpretationIndisponible;
import ca.vinaitsolution.telesoin.domain.libelle.CatalogueDesLibelles;
import ca.vinaitsolution.telesoin.domain.libelle.CleDeLibelle;
import ca.vinaitsolution.telesoin.domain.libelle.LangueDeLibelle;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.AccesVhpRefuse;
import ca.vinaitsolution.telesoin.infrastructure.plateforme.CatalogueDesLibellesParRessources;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.MotifDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RefusMotive;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.cles.CleDetruite;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.plateforme.FonctionnaliteNonOfferte;
import ca.vinaitsolution.telesoin.domain.route.MoteurDeRoutesIndisponible;
import ca.vinaitsolution.telesoin.domain.plateforme.ModuleInactif;
import ca.vinaitsolution.telesoin.infrastructure.securite.FiltreDuModuleVhp;
import jakarta.validation.ConstraintViolationException;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Optional;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.MultipartException;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Traduction des exceptions en réponses HTTP, au format {@code application/problem+json}.
 *
 * <p>Deux règles constantes :
 *
 * <ul>
 *   <li><strong>les messages sont rédigés à l'intention de l'utilisateur</strong> — l'interface les
 *       affiche tels quels ; c'est pourquoi les contraintes de validation portent toutes un
 *       {@code message} explicite plutôt que le libellé technique par défaut. Les titres et les refus
 *       que ce gestionnaire rédige lui-même suivent la langue de la requête ({@code Accept-Language},
 *       {@code i18n/refus_<langue>.properties}, ADR-0121), comme les refus du domaine qui portent leur
 *       motif traduisible (ADR-0123); les autres restent en français. La
 *       propriété {@code langue} dit en quelle langue est rédigé le {@code detail}, pour que
 *       l'interface l'annonce (WCAG 3.1.2) ;</li>
 *   <li><strong>aucune trace technique n'est exposée</strong> — ni classe, ni pile d'appels, ni
 *       fragment de requête. Un attaquant n'apprend rien de nos erreurs.</li>
 * </ul>
 */
@RestControllerAdvice
public class GestionnaireErreurs {

    /** Propriété du problème qui dit la langue du {@code detail} (ADR-0121). */
    static final String LANGUE = "langue";

    private static final Logger JOURNAL = LoggerFactory.getLogger(GestionnaireErreurs.class);

    private final CatalogueDesLibelles refus;

    public GestionnaireErreurs() {
        this(CatalogueDesLibellesParRessources.desRefus().charger());
    }

    GestionnaireErreurs(CatalogueDesLibelles refus) {
        this.refus = refus;
    }

    /** Violation d'une contrainte sur un corps de requête : un message par champ fautif. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail corpsInvalide(MethodArgumentNotValidException exception) {
        Map<String, String> parChamp = new LinkedHashMap<>();
        exception.getBindingResult().getAllErrors().forEach(erreur -> {
            String champ = erreur instanceof FieldError fieldError ? fieldError.getField() : "requête";
            parChamp.putIfAbsent(champ, erreur.getDefaultMessage());
        });

        ProblemDetail probleme = probleme(HttpStatus.BAD_REQUEST, "donnees-invalides");
        premierMessage(probleme, parChamp);
        probleme.setProperty("champs", parChamp);
        return probleme;
    }

    /** Violation d'une contrainte sur un paramètre de méthode (chemin, requête, élément de liste). */
    @ExceptionHandler(ConstraintViolationException.class)
    public ProblemDetail parametreInvalide(ConstraintViolationException exception) {
        Map<String, String> parChamp = new LinkedHashMap<>();
        exception.getConstraintViolations().forEach(violation ->
                parChamp.putIfAbsent(violation.getPropertyPath().toString(), violation.getMessage()));

        ProblemDetail probleme = probleme(HttpStatus.BAD_REQUEST, "parametre-invalide");
        premierMessage(probleme, parChamp);
        probleme.setProperty("champs", parChamp);
        return probleme;
    }

    @ExceptionHandler(RegleMetierViolee.class)
    public ProblemDetail regleMetierViolee(RegleMetierViolee exception) {
        ProblemDetail probleme = probleme(HttpStatus.UNPROCESSABLE_ENTITY, "regle-metier");
        duDomaine(probleme, exception);
        return probleme;
    }

    @ExceptionHandler(AccesRefuse.class)
    public ProblemDetail accesRefuse(AccesRefuse exception) {
        ProblemDetail probleme = probleme(HttpStatus.FORBIDDEN, "acces-refuse");
        duDomaine(probleme, exception);
        return probleme;
    }

    /**
     * Le module SAD de l'établissement n'est pas ouvert sur la plateforme VHP (US-639, ADR-0271) : 403 s'il faut
     * s'adresser à son administration, 503 et un délai s'il suffit de réessayer. La clé stable distingue les deux.
     */
    @ExceptionHandler(AccesVhpRefuse.class)
    public ResponseEntity<ProblemDetail> accesVhpRefuse(AccesVhpRefuse exception) {
        HttpStatus statut = FiltreDuModuleVhp.statut(exception);
        ProblemDetail probleme = probleme(statut, exception.estPassager() ? "module-vhp-inverifiable"
                : "module-vhp-inactif");
        duDomaine(probleme, exception);
        probleme.setProperty("code", exception.code());
        ResponseEntity.BodyBuilder reponse = ResponseEntity.status(statut);
        return (exception.estPassager() ? reponse.header(HttpHeaders.RETRY_AFTER, "60") : reponse).body(probleme);
    }

    /**
     * Refus prononcé par Spring Security, en amont du domaine. Le message reste volontairement
     * générique : préciser quel rôle manque renseignerait un attaquant sur le modèle d'habilitation.
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail accesRefuseParLeCadre(AccessDeniedException exception) {
        ProblemDetail probleme = probleme(HttpStatus.FORBIDDEN, "acces-refuse");
        redige(probleme, "refus.detail.habilitations");
        return probleme;
    }

    /**
     * US-104 — fonction d'un module que l'établissement n'a pas. 404 comme toute ressource absente,
     * avec une clé stable que l'interface traduit sans analyser le message.
     */
    /** US-567 : une fonctionnalité retirée à l'établissement, introuvable comme un module inactif. */
    @ExceptionHandler(FonctionnaliteNonOfferte.class)
    public ProblemDetail fonctionnaliteNonOfferte(FonctionnaliteNonOfferte exception) {
        ProblemDetail probleme = moduleInactif(exception);
        probleme.setProperty("code", FonctionnaliteNonOfferte.CODE);
        probleme.setProperty("fonctionnalite", exception.fonctionnalite().valeur());
        return probleme;
    }

    @ExceptionHandler(ModuleInactif.class)
    public ProblemDetail moduleInactif(ModuleInactif exception) {
        ProblemDetail probleme = probleme(HttpStatus.NOT_FOUND, "module-inactif");
        duDomaine(probleme, exception);
        probleme.setProperty("code", ModuleInactif.CODE);
        probleme.setProperty("module", exception.module().valeur());
        return probleme;
    }

    /**
     * Contenu chiffré par une clé détruite (effacement cryptographique, Devis 22.4; ADR-0060) : 410 et non 404 — il
     * a existé, et il est devenu illisible à dessein.
     */
    @ExceptionHandler(CleDetruite.class)
    public ProblemDetail cleDetruite(CleDetruite exception) {
        ProblemDetail probleme = probleme(HttpStatus.GONE, "contenu-detruit");
        duDomaine(probleme, exception);
        return probleme;
    }

    @ExceptionHandler(RessourceIntrouvable.class)
    public ProblemDetail ressourceIntrouvable(RessourceIntrouvable exception) {
        ProblemDetail probleme = probleme(HttpStatus.NOT_FOUND, "introuvable");
        duDomaine(probleme, exception);
        return probleme;
    }

    /**
     * L'aide à l'interprétation ne répond pas.
     *
     * <p>503 et non 500 : ce n'est pas la plateforme qui est en défaut, c'est un service qui manque,
     * et le geste utile est de réessayer. Un 500 conduirait l'écran à afficher « une erreur est
     * survenue » — la personne renoncerait, alors que la lecture aboutira sans doute dans une minute.
     *
     * <p>Le message est repris tel quel : il dit ce qui manque, jamais une trace technique.
     */
    @ExceptionHandler(InterpretationIndisponible.class)
    public ProblemDetail interpretationIndisponible(InterpretationIndisponible exception) {
        ProblemDetail probleme = probleme(HttpStatus.SERVICE_UNAVAILABLE, "interpretation-indisponible");
        // Une seule phrase avec le message du domaine, rédigé en français : elle s'annonce en français.
        duDomaine(probleme, exception.getMessage()
                + " Vous pouvez réessayer ; le dossier reste consultable entre-temps.");
        return probleme;
    }

    /**
     * L'assistant de l'usager ne répond pas (US-651) : 503, et la voie qui reste ouverte — écrire à l'équipe.
     *
     * <p>Le message de l'exception ne part pas à l'écran : il nomme l'erreur technique du moteur distant.
     */
    @ExceptionHandler(AssistanceIndisponible.class)
    public ProblemDetail assistanceIndisponible(AssistanceIndisponible exception) {
        JOURNAL.warn("Assistant indisponible : {}", exception.getMessage());
        ProblemDetail probleme = probleme(HttpStatus.SERVICE_UNAVAILABLE, "assistance-indisponible");
        redige(probleme, "refus.detail.assistance-indisponible");
        return probleme;
    }

    /** Le guide de l'application ne répond pas (US-651) : 503; le mode d'emploi, lui, reste consultable. */
    @ExceptionHandler(GuideIndisponible.class)
    public ProblemDetail guideIndisponible(GuideIndisponible exception) {
        JOURNAL.warn("Guide de l'application indisponible : {}", exception.getMessage());
        ProblemDetail probleme = probleme(HttpStatus.SERVICE_UNAVAILABLE, "guide-indisponible");
        redige(probleme, "refus.detail.guide-indisponible");
        return probleme;
    }

    /** L'index patient n'a pas répondu, ou a refusé : l'inscription à la main reste ouverte (ADR-0111). */
    @ExceptionHandler(IndexPatientIndisponible.class)
    public ProblemDetail indexPatientIndisponible(IndexPatientIndisponible exception) {
        ProblemDetail probleme = probleme(HttpStatus.SERVICE_UNAVAILABLE, "index-patient-indisponible");
        duDomaine(probleme, exception);
        return probleme;
    }

    /**
     * Un moteur des routes manque (ADR-0062) : un 503 qui dit que la planification à la main reste ouverte. Le message
     * du moteur nomme un réglage du serveur : il va au journal, pour l'exploitation, et non à l'écran.
     */
    @ExceptionHandler(MoteurDeRoutesIndisponible.class)
    public ProblemDetail moteurDeRoutesIndisponible(MoteurDeRoutesIndisponible exception) {
        JOURNAL.warn("Planification des routes indisponible : {}", exception.getMessage());
        ProblemDetail probleme = probleme(HttpStatus.SERVICE_UNAVAILABLE, "routes-indisponibles");
        redige(probleme, "refus.detail.routes-indisponibles");
        return probleme;
    }

    /**
     * Une valeur que le cas d'utilisation ou un objet valeur n'a pas su lire (identifiant mal formé reçu en texte,
     * élément répété d'une liste) : la requête est fautive, non le serveur. Le balayage d'intrusion (TI-INFO-01,
     * ADR-0145) les recevait en 500; le message de l'exception n'est jamais rendu.
     */
    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail argumentInvalide(IllegalArgumentException exception) {
        ProblemDetail probleme = probleme(HttpStatus.BAD_REQUEST, "requete-invalide");
        redige(probleme, "refus.detail.requete-invalide");
        return probleme;
    }

    /** Un corps qui n'est pas en plusieurs parties là où un fichier est attendu (TI-INFO-01, ADR-0145). */
    @ExceptionHandler(MultipartException.class)
    public ProblemDetail corpsNonMultipart(MultipartException exception) {
        ProblemDetail probleme = probleme(HttpStatus.BAD_REQUEST, "requete-invalide");
        redige(probleme, "refus.detail.requete-invalide");
        return probleme;
    }

    /**
     * Une contrainte de la base a refusé l'écriture (doublon, longueur de colonne). 409 sans un mot de la base : ni
     * nom de contrainte, ni de table, ni fragment SQL (TI-INFO-01, ADR-0145).
     */
    @ExceptionHandler(DataIntegrityViolationException.class)
    public ProblemDetail conflit(DataIntegrityViolationException exception) {
        ProblemDetail probleme = probleme(HttpStatus.CONFLICT, "conflit");
        redige(probleme, "refus.detail.conflit");
        return probleme;
    }

    /** Le message de la première contrainte, rédigé en français; à défaut, le refus général, dans la langue demandée. */
    private void premierMessage(ProblemDetail probleme, Map<String, String> parChamp) {
        parChamp.values().stream().filter(message -> message != null && !message.isBlank()).findFirst()
                .ifPresentOrElse(message -> duDomaine(probleme, message),
                        () -> redige(probleme, "refus.detail.requete-invalide"));
    }

    private ProblemDetail probleme(HttpStatus statut, String titre) {
        ProblemDetail probleme = ProblemDetail.forStatus(statut);
        probleme.setTitle(refus.livre(new CleDeLibelle("refus.titre." + titre), langueDemandee()));
        return probleme;
    }

    /** Un refus rédigé ici, dans la langue demandée. */
    private void redige(ProblemDetail probleme, String cle) {
        LangueDeLibelle langue = langueDemandee();
        probleme.setDetail(refus.livre(new CleDeLibelle(cle), langue));
        probleme.setProperty(LANGUE, langue.code());
    }

    /** Un refus rédigé par le domaine, en français. */
    private static void duDomaine(ProblemDetail probleme, String detail) {
        probleme.setDetail(detail);
        probleme.setProperty(LANGUE, LangueDeLibelle.FRANCAIS.code());
    }

    /**
     * Un refus du domaine : dans la langue demandée s'il porte un motif que cette langue traduit (ADR-0123),
     * sinon tel que le domaine l'a rédigé, en français — et la propriété {@code langue} le dit.
     */
    private void duDomaine(ProblemDetail probleme, RuntimeException exception) {
        LangueDeLibelle langue = langueDemandee();
        Optional<String> traduit = exception instanceof RefusMotive motive && !LangueDeLibelle.FRANCAIS.equals(langue)
                ? motive.motif().flatMap(motif -> traduire(motif, langue)) : Optional.empty();
        traduit.ifPresentOrElse(texte -> {
            probleme.setDetail(texte);
            probleme.setProperty(LANGUE, langue.code());
        }, () -> duDomaine(probleme, exception.getMessage()));
    }

    private Optional<String> traduire(MotifDeRefus motif, LangueDeLibelle langue) {
        return refus.traduction(new CleDeLibelle(motif.cle()), langue)
                .map(gabarit -> motif.rediger(gabarit, parametre -> miseEnForme(parametre, langue)));
    }

    /**
     * Un nombre ou un jour cité, à la forme de la langue demandée; un refus cité par celui-ci (US-604), traduit à son
     * tour — en français s'il ne l'est pas.
     */
    private String miseEnForme(ParametreDeRefus parametre, LangueDeLibelle langue) {
        Locale region = Locale.forLanguageTag(langue.code() + "-CA");
        return switch (parametre) {
            case ParametreDeRefus.Nombre nombre -> NumberFormat.getIntegerInstance(region).format(nombre.valeur());
            case ParametreDeRefus.Jour jour ->
                    DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(region).format(jour.valeur());
            case ParametreDeRefus.Texte texte -> texte.enFrancais();
            case ParametreDeRefus.Motifs motifs -> motifs.motifs().stream()
                    .map(cite -> traduire(cite, langue).orElseGet(cite::enFrancais))
                    .collect(Collectors.joining(" "));
        };
    }

    /** La langue de la requête en cours, si elle est livrée; le français hors requête ou à défaut. */
    private LangueDeLibelle langueDemandee() {
        String etiquette = RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes requete
                ? requete.getRequest().getHeader("Accept-Language") : null;
        LangueDeLibelle demandee = LangueDeLibelle.depuisEtiquette(etiquette);
        return refus.langues().contains(demandee) ? demandee : LangueDeLibelle.FRANCAIS;
    }

    /**
     * Fichier au-delà du plafond global des téléversements.
     *
     * <p>Sans ce traitement, le dépassement remontait en erreur générique : la personne ne savait
     * pas que c'était la taille du fichier qui posait problème.
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ProblemDetail fichierTropGros(MaxUploadSizeExceededException exception) {
        ProblemDetail probleme = probleme(HttpStatus.PAYLOAD_TOO_LARGE, "fichier-trop-volumineux");
        redige(probleme, "refus.detail.fichier-trop-volumineux");
        return probleme;
    }

    /**
     * Trop de tentatives d'authentification (devis 18.14) : 429 et l'attente en secondes.
     *
     * <p>{@code Retry-After} dit quand réessayer sans dire quelle limite a joué.
     */
    @ExceptionHandler(TropDeTentatives.class)
    public org.springframework.http.ResponseEntity<ProblemDetail> tropDeTentatives(TropDeTentatives exception) {
        ProblemDetail probleme = probleme(HttpStatus.TOO_MANY_REQUESTS, "trop-de-tentatives");
        duDomaine(probleme, exception);
        return org.springframework.http.ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header("Retry-After", Long.toString(Math.max(1, exception.attente().toSeconds())))
                .body(probleme);
    }
}
