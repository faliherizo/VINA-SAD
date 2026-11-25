package ca.vinaitsolution.telesoin.application.billetterie;

import ca.vinaitsolution.telesoin.application.incident.SuiteDesSignaux;
import ca.vinaitsolution.telesoin.domain.billetterie.BilletDeSoutien;
import ca.vinaitsolution.telesoin.domain.billetterie.EtatDuBillet;
import ca.vinaitsolution.telesoin.domain.billetterie.Geste;
import ca.vinaitsolution.telesoin.domain.billetterie.NatureDeLEvenement;
import ca.vinaitsolution.telesoin.domain.billetterie.OccurrenceDIncident;
import ca.vinaitsolution.telesoin.domain.billetterie.PrioriteDeSoutien;
import ca.vinaitsolution.telesoin.domain.incident.EtatDuSignal;
import ca.vinaitsolution.telesoin.domain.incident.GraviteDIncident;
import ca.vinaitsolution.telesoin.domain.incident.SignalDAlerte;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Devis 14.2, 14.4 (ADR-0100, ADR-0105) — une alerte P1 ou P2 de la supervision ouvre d'elle-même une demande de
 * soutien, qualifiée à sa gravité; une nouvelle occurrence de la même alerte, tant que la demande n'est pas fermée,
 * s'y rattache; le rétablissement annoncé s'y note. Le soutien la prend ensuite en charge comme toute autre.
 *
 * <p>Idempotent : appelé pour chaque signal reçu, répété ou non, il ne fait rien de ce qui est déjà fait — une
 * occurrence se reconnaît à son début, un rétablissement à son instant. Les alertes P3, P4 et non qualifiées restent
 * au seul registre des incidents. Sans personne à l'origine, l'acte n'est pas au journal d'utilisation : l'historique
 * en ajout seul de la demande en est la trace.
 */
public class OuvrirLesDemandesDesIncidents implements SuiteDesSignaux {

    private final PortesDeLaBilletterie portes;

    public OuvrirLesDemandesDesIncidents(PortesDeLaBilletterie portes) {
        this.portes = portes;
    }

    @Override
    public void signalRecu(SignalDAlerte signal) {
        Optional<PrioriteDeSoutien> priorite = urgence(signal.gravite());
        if (priorite.isEmpty()) {
            return;
        }
        OccurrenceDIncident occurrence = new OccurrenceDIncident(signal.empreinte(), signal.debutA(), signal.alerte(),
                signal.resume());
        List<BilletDeSoutien> existantes = portes.billetterie().ouvertesPourLAlerte(signal.empreinte());
        Optional<BilletDeSoutien> connue = existantes.stream().filter(billet -> porte(billet, occurrence)).findFirst();
        if (signal.etat() == EtatDuSignal.RESOLU) {
            connue.ifPresent(billet -> retablir(billet, signal.retabliA().orElse(signal.recuA())));
        } else if (connue.isEmpty()) {
            declencher(occurrence, priorite.get(), existantes);
        }
    }

    private static Optional<PrioriteDeSoutien> urgence(GraviteDIncident gravite) {
        return switch (gravite) {
            case P1 -> Optional.of(PrioriteDeSoutien.P1);
            case P2 -> Optional.of(PrioriteDeSoutien.P2);
            case P3, P4, NON_QUALIFIEE -> Optional.empty();
        };
    }

    /** La demande ouverte pour cette occurrence, ou à laquelle elle a été rattachée (le fait porte son début). */
    private static boolean porte(BilletDeSoutien billet, OccurrenceDIncident occurrence) {
        return billet.incident().filter(origine -> origine.debutA().equals(occurrence.debutA())).isPresent()
                || billet.evenements().stream().anyMatch(evenement -> evenement.nature()
                == NatureDeLEvenement.RATTACHEMENT_D_INCIDENT && evenement.survenuA().equals(occurrence.debutA()));
    }

    private void declencher(OccurrenceDIncident occurrence, PrioriteDeSoutien priorite,
                            List<BilletDeSoutien> existantes) {
        Optional<BilletDeSoutien> enCours = existantes.stream()
                .filter(billet -> billet.etat() != EtatDuBillet.FERME).findFirst();
        if (enCours.isPresent()) {
            BilletDeSoutien billet = enCours.get();
            portes.billetterie().consigner(billet.rattacher(supervision(occurrence.debutA()), occurrence));
            return;
        }
        portes.billetterie().ouvrir(BilletDeSoutien.ouvrirPourUnIncident(portes.ouverture(BilletDeSoutien.SUPERVISION),
                occurrence, priorite, portes.identifiants().get()));
    }

    private void retablir(BilletDeSoutien billet, Instant retabliA) {
        boolean dejaNote = billet.evenements().stream().anyMatch(evenement -> evenement.nature()
                == NatureDeLEvenement.RETABLISSEMENT_D_INCIDENT && evenement.survenuA().equals(retabliA));
        if (!dejaNote) {
            portes.billetterie().consigner(billet.noterLeRetablissement(supervision(retabliA)));
        }
    }

    /** Un geste de la supervision, à l'instant que dit l'alerte. */
    private Geste supervision(Instant a) {
        return new Geste(portes.identifiants().get(), BilletDeSoutien.SUPERVISION, a);
    }
}
