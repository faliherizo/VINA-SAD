package ca.vinaitsolution.telesoin.application.billetterie;

import ca.vinaitsolution.telesoin.domain.billetterie.BilletDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.CategorieDeDemande;
import ca.vinaitsolution.telesoin.domain.billetterie.Echeance;
import ca.vinaitsolution.telesoin.domain.billetterie.EcheancesDuBillet;
import ca.vinaitsolution.telesoin.domain.billetterie.EtatDuBillet;
import ca.vinaitsolution.telesoin.domain.billetterie.EvenementDuBillet;
import ca.vinaitsolution.telesoin.domain.billetterie.NatureDeLEvenement;
import ca.vinaitsolution.telesoin.domain.billetterie.PrioriteDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.ReglesDuSoutien;
import ca.vinaitsolution.telesoin.domain.incident.RespectDeLaCible;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Une demande de soutien telle que l'écran et l'API la rendent (ADR-0105). Une valeur absente est {@code null} :
 * une demande non qualifiée n'a pas de priorité, une demande en cours pas de résolution. Le demandeur ne reçoit que
 * les faits publics; le soutien, aussi ses notes internes.
 *
 * @param etablissement {@code null} pour une demande ouverte par la supervision
 * @param incident      l'alerte d'origine, pour une demande de la supervision
 */
public record VueDuBillet(UUID identifiant, String numero, String etablissement, String demandeur,
                          CategorieDeDemande categorie, String objet, String description,
                          PrioriteDeSoutien graviteDeclaree, PrioriteDeSoutien priorite, EtatDuBillet etat,
                          Instant ouvertA, VueDeLEcheance priseEnCharge, VueDeLEcheance resolution,
                          Incident incident, List<Fait> faits) {

    /** Un délai : départ, échéance, geste, jugement et délai réel en minutes d'horloge. */
    public record VueDeLEcheance(Instant depuis, Instant limite, Instant atteinte, RespectDeLaCible respect,
                                 Long delaiReelMinutes) {

        static VueDeLEcheance de(Echeance echeance) {
            return new VueDeLEcheance(echeance.depuis().orElse(null), echeance.limite().orElse(null),
                    echeance.atteinte().orElse(null), echeance.respect(),
                    echeance.delaiReel().map(Duration::toMinutes).orElse(null));
        }
    }

    /** L'alerte de la supervision à l'origine de la demande, et son rétablissement s'il est annoncé. */
    public record Incident(String empreinte, String alerte, Instant debutA, Instant retabliA) {
    }

    /** Un fait de l'historique. */
    public record Fait(UUID identifiant, NatureDeLEvenement nature, String auteur, Instant survenuA, String texte,
                       boolean interne, PrioriteDeSoutien priorite) {

        static Fait de(EvenementDuBillet evenement) {
            return new Fait(evenement.identifiant(), evenement.nature(), evenement.auteur(), evenement.survenuA(),
                    evenement.texte(), evenement.interne(), evenement.priorite().orElse(null));
        }
    }

    static VueDuBillet de(BilletDeSoutien billet, ReglesDuSoutien regles, Instant maintenant, boolean pourLeSoutien) {
        EcheancesDuBillet echeances = regles.evaluer(billet, maintenant);
        List<EvenementDuBillet> faits = pourLeSoutien ? billet.evenements() : billet.evenementsPublics();
        return new VueDuBillet(billet.identifiant(), billet.numero().valeur(),
                billet.etablissement().map(IdentifiantEtablissement::code).orElse(null), billet.demandeur(),
                billet.saisie().categorie(), billet.saisie().objet(), billet.saisie().description(),
                billet.saisie().graviteDeclaree(), billet.priorite().orElse(null), billet.etat(), billet.ouvertA(),
                VueDeLEcheance.de(echeances.priseEnCharge()), VueDeLEcheance.de(echeances.resolution()),
                billet.incident().map(occurrence -> new Incident(occurrence.empreinte().valeur(), occurrence.alerte(),
                        occurrence.debutA(), billet.incidentRetabliA().orElse(null))).orElse(null),
                faits.stream().map(Fait::de).toList());
    }
}
