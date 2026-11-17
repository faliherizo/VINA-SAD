package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.identite.ConsulterLesLicences;
import ca.vinaitsolution.telesoin.application.journal.ConsulterUtilisation;
import ca.vinaitsolution.telesoin.domain.identite.DecompteDeLicences;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Duration;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Utilisation clinique réelle de la plateforme (section 17.3 de l'avis).
 *
 * <p>La période de référence est un paramètre : la définition de l'« intervenant actif » donnée en
 * réponse à la question 9 propose sept jours, mais l'équipe d'évaluation doit pouvoir en retenir une
 * autre et recalculer sur les mêmes faits.
 */
@RestController
@RequestMapping("/api/utilisation")
public class UtilisationController {

    private final ConsulterUtilisation consulterUtilisation;
    private final ConsulterLesLicences consulterLesLicences;
    private final FournisseurContexte fournisseurContexte;

    public UtilisationController(ConsulterUtilisation consulterUtilisation,
                                 ConsulterLesLicences consulterLesLicences,
                                 FournisseurContexte fournisseurContexte) {
        this.consulterUtilisation = consulterUtilisation;
        this.consulterLesLicences = consulterLesLicences;
        this.fournisseurContexte = fournisseurContexte;
    }

    @GetMapping
    public ConsulterUtilisation.Utilisation utilisation(
            HttpServletRequest requete,
            @RequestParam(required = false) Integer joursDeReference) {

        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        Duration periode = joursDeReference == null ? null : Duration.ofDays(joursDeReference);
        return consulterUtilisation.executer(contexte, periode);
    }

    /**
     * Décompte des licences d'intervenants — le dernier compteur exigé par la section 12.
     *
     * <p>Sous « /api/utilisation » et non sous la volumétrie clinique : c'est un chiffre de gestion,
     * et l'habilitation qui l'ouvre n'est pas celle qui ouvre les dossiers.
     */
    /**
     * Vue transportée des licences.
     *
     * <p>Un intermédiaire, et non le type du domaine directement : les deux chiffres qui comptent
     * le plus — les postes inutilisés et la règle appliquée — sont <em>calculés</em>, et un
     * sérialiseur ne rend que les composantes d'un enregistrement. Ils disparaissaient donc de la
     * réponse sans erreur ni avertissement. Les rendre ici est aussi ce qui garde le domaine
     * ignorant de Jackson.
     */
    public record VueDesLicences(long postesOuverts, long postesOccupes, long postesInutilises,
                                 long postesSuspendus, long joursDeReference,
                                 String definitionRetenue) {

        static VueDesLicences depuis(DecompteDeLicences decompte) {
            return new VueDesLicences(decompte.postesOuverts(), decompte.postesOccupes(),
                    decompte.postesInutilises(), decompte.postesSuspendus(),
                    decompte.joursDeReference(), decompte.definitionRetenue());
        }
    }

    @GetMapping("/licences")
    public VueDesLicences licences(
            HttpServletRequest requete,
            @RequestParam(required = false) Integer joursDeReference) {

        ContexteAutorisation contexte = fournisseurContexte.depuis(requete);
        Duration periode = joursDeReference == null ? null : Duration.ofDays(joursDeReference);
        return VueDesLicences.depuis(consulterLesLicences.executer(contexte, periode));
    }
}
