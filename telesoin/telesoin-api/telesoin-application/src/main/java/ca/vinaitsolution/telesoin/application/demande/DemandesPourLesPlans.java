package ca.vinaitsolution.telesoin.application.demande;

import ca.vinaitsolution.telesoin.application.chronologie.LectureDUneRubrique;
import ca.vinaitsolution.telesoin.domain.demande.DemandeDeService;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Les demandes de services telles que les plans d'intervention les lisent (critère 4.2 du Devis, ADR-0124) : un
 * identifiant, l'usager, un libellé, l'état et la réception — rien d'autre ne quitte le contexte « demandes ».
 * Le port des plans ({@code DemandesDOrigine}) est implanté au démarrage sur cette lecture : les deux modules,
 * activables séparément, ne se requièrent pas l'un l'autre.
 *
 * <p>Sous les droits de la propre lecture des demandes : sans la permission de consulter les demandes, aucune ne
 * se montre; une demande d'une équipe hors de la portée de la personne, ou d'un autre établissement, n'existe pas.
 * Le dépôt lit dans l'établissement du contexte (sécurité au niveau des lignes); l'établissement est revérifié ici,
 * pour qu'un dépôt qui fuirait ne suffise pas à rattacher un plan à la demande d'un autre établissement.
 */
public class DemandesPourLesPlans {

    /** Au-delà, l'objet est abrégé : le libellé tient sur une ligne d'une liste de choix. */
    static final int OBJET_AFFICHE = 80;

    private final AccesAuxDemandes acces;

    /** Une demande lisible : de quoi la nommer sous un plan. */
    public record DemandeLisible(UUID identifiant, IdentifiantUsager usager, String libelle, String etat,
                                 Instant recueA) {
    }

    public DemandesPourLesPlans(SourcesDesDemandes sources) {
        this.acces = new AccesAuxDemandes(sources);
    }

    public List<DemandeLisible> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return LectureDUneRubrique.siLisible(() -> AccesAuxDemandes.exigerLaConsultation(contexte), () -> {
            RedactionDesVues redaction = new RedactionDesVues(acces, contexte);
            return acces.sources().demandes().deLUsager(contexte, usager).stream()
                    .filter(demande -> estLisible(contexte, demande))
                    .map(demande -> origine(redaction, demande))
                    .toList();
        });
    }

    public Optional<DemandeLisible> lisible(ContexteAutorisation contexte, UUID demande) {
        if (!LectureDUneRubrique.estLisible(() -> AccesAuxDemandes.exigerLaConsultation(contexte))) {
            return Optional.empty();
        }
        return acces.sources().demandes().demande(contexte, demande)
                .filter(trouvee -> estLisible(contexte, trouvee))
                .map(trouvee -> origine(new RedactionDesVues(acces, contexte), trouvee));
    }

    private boolean estLisible(ContexteAutorisation contexte, DemandeDeService demande) {
        return demande.etablissement().equals(contexte.etablissement())
                && acces.couvre(contexte, AccesAuxDemandes.CONSULTER, demande.equipe());
    }

    private static DemandeLisible origine(RedactionDesVues redaction, DemandeDeService demande) {
        String service = redaction.valeurs().choix(demande.rattachements().service()).libelle();
        String etat = redaction.cycleDe(demande).etat(demande.position().etat()).libelle();
        return new DemandeLisible(demande.identifiant(), demande.usager(),
                service + " — " + abrege(demande.objet()), etat, demande.recueA());
    }

    static String abrege(String objet) {
        String uneLigne = objet.strip().replaceAll("\\s+", " ");
        return uneLigne.length() <= OBJET_AFFICHE ? uneLigne : uneLigne.substring(0, OBJET_AFFICHE - 1).strip() + "…";
    }
}
