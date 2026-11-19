package ca.vinaitsolution.telesoin.infrastructure.web;

import ca.vinaitsolution.telesoin.application.horaire.ConsulterLesHoraires;
import ca.vinaitsolution.telesoin.application.horaire.GererLesAbsences;
import ca.vinaitsolution.telesoin.application.horaire.GererLesHoraires;
import ca.vinaitsolution.telesoin.application.horaire.VuesDesHoraires;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.infrastructure.securite.FournisseurContexte;
import jakarta.servlet.http.HttpServletRequest;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.springframework.format.annotation.DateTimeFormat;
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
 * Horaires, exceptions, absences et disponibilités des intervenants (critère 5.1 du Devis, ADR-0033).
 * Les droits et la portée d'équipe se décident dans les cas d'utilisation; les saisies se valident dans
 * le domaine, qui dit quoi corriger. Les heures sont locales à l'établissement.
 */
@RestController
@RequestMapping("/api/horaires")
public class HorairesController {

    private final ConsulterLesHoraires consulter;
    private final GererLesHoraires horaires;
    private final GererLesAbsences absences;
    private final FournisseurContexte fournisseurContexte;

    public HorairesController(ConsulterLesHoraires consulter, GererLesHoraires horaires, GererLesAbsences absences,
                              FournisseurContexte fournisseurContexte) {
        this.consulter = consulter;
        this.horaires = horaires;
        this.absences = absences;
        this.fournisseurContexte = fournisseurContexte;
    }

    public record DemandeMotif(String motif) {
    }

    @GetMapping("/mon-horaire")
    public VuesDesHoraires.VueHoraire monHoraire(HttpServletRequest requete, @RequestParam(required = false)
                                                 @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate semaine) {
        return consulter.monHoraire(contexte(requete), semaine);
    }

    @PostMapping("/mon-horaire/absences")
    @ResponseStatus(HttpStatus.CREATED)
    public VuesDesHoraires.VueAbsence declarerMonAbsence(HttpServletRequest requete,
                                                         @RequestBody GererLesAbsences.CommandeAbsence commande) {
        return absences.declarerMonAbsence(contexte(requete), commande);
    }

    @GetMapping("/intervenants")
    public List<VuesDesHoraires.VueIntervenant> intervenants(HttpServletRequest requete) {
        return consulter.intervenants(contexte(requete));
    }

    @GetMapping("/intervenants/{intervenant}")
    public VuesDesHoraires.VueHoraire horaire(HttpServletRequest requete, @PathVariable String intervenant,
                                              @RequestParam(required = false)
                                              @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate semaine) {
        return consulter.horaire(contexte(requete), intervenant, semaine);
    }

    @PostMapping("/intervenants/{intervenant}/versions")
    @ResponseStatus(HttpStatus.CREATED)
    public VuesDesHoraires.VueVersion fixerLHoraire(HttpServletRequest requete, @PathVariable String intervenant,
                                                    @RequestBody GererLesHoraires.CommandeHoraire commande) {
        return horaires.fixerLHoraire(contexte(requete), intervenant, commande);
    }

    @PostMapping("/intervenants/{intervenant}/exceptions")
    @ResponseStatus(HttpStatus.CREATED)
    public VuesDesHoraires.VueException prevoirUneException(HttpServletRequest requete, @PathVariable String intervenant,
                                                            @RequestBody GererLesHoraires.CommandeException commande) {
        return horaires.prevoirUneException(contexte(requete), intervenant, commande);
    }

    @PostMapping("/intervenants/{intervenant}/absences")
    @ResponseStatus(HttpStatus.CREATED)
    public VuesDesHoraires.VueAbsence declarer(HttpServletRequest requete, @PathVariable String intervenant,
                                               @RequestBody GererLesAbsences.CommandeAbsence commande) {
        return absences.declarer(contexte(requete), intervenant, commande);
    }

    @PostMapping("/exceptions/{identifiant}/annulation")
    public VuesDesHoraires.VueException annulerUneException(HttpServletRequest requete, @PathVariable String identifiant,
                                                            @RequestBody DemandeMotif demande) {
        return horaires.annulerUneException(contexte(requete), identifiant, demande.motif());
    }

    @PostMapping("/absences/{identifiant}/annulation")
    public VuesDesHoraires.VueAbsence annulerUneAbsence(HttpServletRequest requete, @PathVariable String identifiant,
                                                        @RequestBody DemandeMotif demande) {
        return absences.annuler(contexte(requete), identifiant, demande.motif());
    }

    @GetMapping("/equipes")
    public List<VuesDesHoraires.VueEquipe> equipes(HttpServletRequest requete) {
        return consulter.equipes(contexte(requete));
    }

    @GetMapping("/equipes/{equipe}/semaine")
    public VuesDesHoraires.VueSemaineDEquipe semaineDEquipe(HttpServletRequest requete, @PathVariable UUID equipe,
                                                            @RequestParam(required = false)
                                                            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
                                                            LocalDate semaine) {
        return consulter.semaineDEquipe(contexte(requete), equipe, semaine);
    }

    private ContexteAutorisation contexte(HttpServletRequest requete) {
        return fournisseurContexte.depuis(requete);
    }
}
