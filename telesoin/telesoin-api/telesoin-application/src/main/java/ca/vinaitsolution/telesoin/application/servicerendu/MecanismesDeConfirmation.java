package ca.vinaitsolution.telesoin.application.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.servicerendu.OccurrencePrevue;
import ca.vinaitsolution.telesoin.domain.servicerendu.ReglesDesServicesRendus;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/**
 * Le registre des mécanismes de confirmation (critère 7.6, ADR-0043). Un mécanisme est employable s'il
 * est livré, offert par l'établissement (paramètres du module) et permis à la personne sur cette
 * occurrence (permissions de ses rôles) : aucun n'est imposé à tous les contextes.
 */
final class MecanismesDeConfirmation {

    private final Map<ModeDeConfirmation, MecanismeDeConfirmation> parMode = new EnumMap<>(ModeDeConfirmation.class);

    MecanismesDeConfirmation(List<MecanismeDeConfirmation> livres) {
        livres.forEach(mecanisme -> parMode.put(mecanisme.mode(), mecanisme));
    }

    /**
     * Les trois mécanismes livrés, dont celui du partenaire sous mandat (critère 8.5, ADR-0047); la question 7.6
     * du Devis dira s'il en faut d'autres.
     */
    static MecanismesDeConfirmation livres() {
        return new MecanismesDeConfirmation(List.of(new ConfirmationParLIntervenant(), new SaisieAdministrative(),
                new ConfirmationParLePartenaire()));
    }

    /** Les mécanismes que la personne peut employer sur cette occurrence. */
    List<ModeDeConfirmation> offerts(ContexteAutorisation contexte, OccurrencePrevue prevue,
                                     AccesAuxServicesRendus acces, ReglesDesServicesRendus regles) {
        return parMode.values().stream().filter(mecanisme -> regles.offre(mecanisme.mode()))
                .filter(mecanisme -> mecanisme.permet(contexte, prevue, acces))
                .map(MecanismeDeConfirmation::mode).toList();
    }

    /** Refuse le mécanisme que l'établissement n'offre pas (422), ou que la personne ne peut employer (403). */
    void exiger(ModeDeConfirmation mode, ContexteAutorisation contexte, OccurrencePrevue prevue,
                AccesAuxServicesRendus acces, ReglesDesServicesRendus regles) {
        regles.exigerOffert(mode);
        MecanismeDeConfirmation mecanisme = parMode.get(mode);
        if (mecanisme == null) {
            throw new RegleMetierViolee("Ce mécanisme de confirmation n'est pas offert dans votre établissement.");
        }
        if (!mecanisme.permet(contexte, prevue, acces)) {
            throw new AccesRefuse(mecanisme.refus());
        }
    }
}
