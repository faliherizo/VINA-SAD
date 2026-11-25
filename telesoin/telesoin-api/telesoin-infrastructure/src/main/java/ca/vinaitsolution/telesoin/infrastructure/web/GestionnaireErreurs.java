package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.domain.interfacage.IndexPatientIndisponible;
import ca.vinaitsolution.telesoin.application.identite.TropDeTentatives;
import ca.vinaitsolution.telesoin.domain.interpretation.InterpretationIndisponible;
import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.cles.CleDetruite;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.plateforme.ModuleInactif;
import jakarta.validation.ConstraintViolationException;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Traduction des exceptions en réponses HTTP, au format {@code application/problem+json}.
 *
 * <p>Deux règles constantes :
 *
 * <ul>
 *   <li><strong>les messages sont rédigés en français, à l'intention de l'utilisateur</strong> —
 *       l'interface les affiche tels quels ; c'est pourquoi les contraintes de validation portent
 *       toutes un {@code message} explicite plutôt que le libellé technique par défaut ;</li>
 *   <li><strong>aucune trace technique n'est exposée</strong> — ni classe, ni pile d'appels, ni
 *       fragment de requête. Un attaquant n'apprend rien de nos erreurs.</li>
 * </ul>
 */
@RestControllerAdvice
public class GestionnaireErreurs {

    /** Violation d'une contrainte sur un corps de requête : un message par champ fautif. */
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail corpsInvalide(MethodArgumentNotValidException exception) {
        Map<String, String> parChamp = new LinkedHashMap<>();
        exception.getBindingResult().getAllErrors().forEach(erreur -> {
            String champ = erreur instanceof FieldError fieldError ? fieldError.getField() : "requête";
            parChamp.putIfAbsent(champ, erreur.getDefaultMessage());
        });

        ProblemDetail probleme = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        probleme.setTitle("Données invalides");
        probleme.setDetail(premierMessage(parChamp));
        probleme.setProperty("champs", parChamp);
        return probleme;
    }

    /** Violation d'une contrainte sur un paramètre de méthode (chemin, requête, élément de liste). */
    @ExceptionHandler(ConstraintViolationException.class)
    public ProblemDetail parametreInvalide(ConstraintViolationException exception) {
        Map<String, String> parChamp = new LinkedHashMap<>();
        exception.getConstraintViolations().forEach(violation ->
                parChamp.putIfAbsent(violation.getPropertyPath().toString(), violation.getMessage()));

        ProblemDetail probleme = ProblemDetail.forStatus(HttpStatus.BAD_REQUEST);
        probleme.setTitle("Paramètre invalide");
        probleme.setDetail(premierMessage(parChamp));
        probleme.setProperty("champs", parChamp);
        return probleme;
    }

    @ExceptionHandler(RegleMetierViolee.class)
    public ProblemDetail regleMetierViolee(RegleMetierViolee exception) {
        ProblemDetail probleme = ProblemDetail.forStatus(HttpStatus.UNPROCESSABLE_ENTITY);
        probleme.setTitle("Règle métier non respectée");
        probleme.setDetail(exception.getMessage());
        return probleme;
    }

    @ExceptionHandler(AccesRefuse.class)
    public ProblemDetail accesRefuse(AccesRefuse exception) {
        ProblemDetail probleme = ProblemDetail.forStatus(HttpStatus.FORBIDDEN);
        probleme.setTitle("Accès refusé");
        probleme.setDetail(exception.getMessage());
        return probleme;
    }

    /**
     * Refus prononcé par Spring Security, en amont du domaine. Le message reste volontairement
     * générique : préciser quel rôle manque renseignerait un attaquant sur le modèle d'habilitation.
     */
    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail accesRefuseParLeCadre(AccessDeniedException exception) {
        ProblemDetail probleme = ProblemDetail.forStatus(HttpStatus.FORBIDDEN);
        probleme.setTitle("Accès refusé");
        probleme.setDetail("Vos habilitations ne permettent pas cette opération.");
        return probleme;
    }

    /**
     * US-104 — fonction d'un module que l'établissement n'a pas. 404 comme toute ressource absente,
     * avec une clé stable que l'interface traduit sans analyser le message.
     */
    @ExceptionHandler(ModuleInactif.class)
    public ProblemDetail moduleInactif(ModuleInactif exception) {
        ProblemDetail probleme = ProblemDetail.forStatus(HttpStatus.NOT_FOUND);
        probleme.setTitle("Fonction non offerte à cet établissement");
        probleme.setDetail(exception.getMessage());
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
        ProblemDetail probleme = ProblemDetail.forStatus(HttpStatus.GONE);
        probleme.setTitle("Contenu détruit");
        probleme.setDetail(exception.getMessage());
        return probleme;
    }

    @ExceptionHandler(RessourceIntrouvable.class)
    public ProblemDetail ressourceIntrouvable(RessourceIntrouvable exception) {
        ProblemDetail probleme = ProblemDetail.forStatus(HttpStatus.NOT_FOUND);
        probleme.setTitle("Ressource introuvable");
        probleme.setDetail(exception.getMessage());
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
        ProblemDetail probleme = ProblemDetail.forStatus(HttpStatus.SERVICE_UNAVAILABLE);
        probleme.setTitle("Aide à l'interprétation indisponible");
        probleme.setDetail(exception.getMessage()
                + " Vous pouvez réessayer ; le dossier reste consultable entre-temps.");
        return probleme;
    }

    /** L'index patient n'a pas répondu, ou a refusé : l'inscription à la main reste ouverte (ADR-0111). */
    @ExceptionHandler(IndexPatientIndisponible.class)
    public ProblemDetail indexPatientIndisponible(IndexPatientIndisponible exception) {
        ProblemDetail probleme = ProblemDetail.forStatus(HttpStatus.SERVICE_UNAVAILABLE);
        probleme.setTitle("Index patient indisponible");
        probleme.setDetail(exception.getMessage());
        return probleme;
    }

    private String premierMessage(Map<String, String> parChamp) {
        return parChamp.values().stream().findFirst().orElse("La requête est invalide.");
    }

    /**
     * Fichier au-delà du plafond global des téléversements.
     *
     * <p>Sans ce traitement, le dépassement remontait en erreur générique : la personne ne savait
     * pas que c'était la taille du fichier qui posait problème.
     */
    @ExceptionHandler(MaxUploadSizeExceededException.class)
    public ProblemDetail fichierTropGros(MaxUploadSizeExceededException exception) {
        ProblemDetail probleme = ProblemDetail.forStatus(HttpStatus.PAYLOAD_TOO_LARGE);
        probleme.setTitle("Fichier trop volumineux");
        probleme.setDetail("Ce fichier dépasse la taille permise. Choisissez un fichier plus léger.");
        return probleme;
    }

    /**
     * Trop de tentatives d'authentification (devis 18.14) : 429 et l'attente en secondes.
     *
     * <p>{@code Retry-After} dit quand réessayer sans dire quelle limite a joué.
     */
    @ExceptionHandler(TropDeTentatives.class)
    public org.springframework.http.ResponseEntity<ProblemDetail> tropDeTentatives(TropDeTentatives exception) {
        ProblemDetail probleme = ProblemDetail.forStatus(HttpStatus.TOO_MANY_REQUESTS);
        probleme.setTitle("Trop de tentatives");
        probleme.setDetail(exception.getMessage());
        return org.springframework.http.ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header("Retry-After", Long.toString(Math.max(1, exception.attente().toSeconds())))
                .body(probleme);
    }
}
