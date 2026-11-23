package ca.vinaitsolution.telesoin.application.interfacage;

import ca.vinaitsolution.telesoin.domain.interfacage.ChangementDeSituation;
import ca.vinaitsolution.telesoin.domain.interfacage.CodeDErreurHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotChangementsDeSituation;
import ca.vinaitsolution.telesoin.domain.interfacage.EnTeteHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.RefusHl7;
import ca.vinaitsolution.telesoin.domain.interfacage.ReglesDesSituations;
import ca.vinaitsolution.telesoin.domain.interfacage.TraitementDeMessage;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.usager.IdentifiantSource;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Reçoit d'un système source autorisé les changements de situation d'un usager (critère 5.4, ADR-0063) : un message
 * ADT dit une hospitalisation, un hébergement, un décès ou un retour à domicile; il est rapproché de l'usager par un
 * identifiant source (PID-3) dont l'autorité (CX-4) est le code, ou le code externe, d'un système déclaré au
 * référentiel {@code systeme-source}, et
 * devient une alerte à l'équipe, qui décide.
 *
 * <p>Un usager introuvable est une erreur de contenu (AE) : le message reste au journal, et se reprend une fois
 * l'identifiant porté à la fiche. Le message d'erreur ne répète pas l'identifiant : le journal ne le recopie pas.
 */
public class SignalerLesChangementsDeSituation implements TraitementDeMessage {

    private final Registres registres;
    private final Reglages reglages;
    private final Supplier<UUID> identifiants;

    /**
     * Où se consignent les changements, qui porte un identifiant source, et les systèmes sources que l'établissement
     * déclare (référentiel {@code systeme-source}).
     */
    public record Registres(DepotChangementsDeSituation changements, Porteurs porteurs,
                            Function<IdentifiantEtablissement, List<ValeurDeReferentiel>> systemes) {
    }

    /** L'usager qui porte cet identifiant source dans l'établissement, s'il en est un. */
    @FunctionalInterface
    public interface Porteurs {
        Optional<IdentifiantUsager> porteur(ContexteAutorisation contexte, IdentifiantSource identifiant);
    }

    /** Les règles de lecture et le fuseau de chaque établissement. */
    public record Reglages(Function<IdentifiantEtablissement, ReglesDesSituations> regles,
                           Function<IdentifiantEtablissement, ZoneId> fuseaux) {
    }

    public SignalerLesChangementsDeSituation(Registres registres, Reglages reglages, Supplier<UUID> identifiants) {
        this.registres = registres;
        this.reglages = reglages;
        this.identifiants = identifiants;
    }

    @Override
    public boolean prendEnCharge(EnTeteHl7 entete) {
        return ReglesDesSituations.EVENEMENTS.contains(entete.typeEtEvenement());
    }

    @Override
    public String traiter(ContexteAutorisation contexte, Recu recu) {
        IdentifiantEtablissement etablissement = contexte.etablissement();
        Optional<ReglesDesSituations.SituationLue> lue = reglages.regles().apply(etablissement)
                .lire(recu.message(), reglages.fuseaux().apply(etablissement));
        if (lue.isEmpty()) {
            return "Sans incidence sur les services à domicile.";
        }
        ReglesDesSituations.SituationLue situation = lue.get();
        IdentifiantUsager usager = usager(contexte, situation);
        registres.changements().signaler(new ChangementDeSituation(identifiants.get(), etablissement, usager,
                situation.nature(), situation.survenue().orElse(recu.recuLe()),
                new ChangementDeSituation.Signalement(recu.identifiant(), recu.message().entete().source(),
                        recu.recuLe()), Optional.empty()));
        return "Changement de situation signalé à l'équipe : " + situation.nature().enClair() + ".";
    }

    private IdentifiantUsager usager(ContexteAutorisation contexte, ReglesDesSituations.SituationLue situation) {
        List<ValeurDeReferentiel> systemes = registres.systemes().apply(contexte.etablissement());
        return situation.identifiants().stream().flatMap(identifiant -> systemes.stream()
                        .filter(systeme -> systeme.active() && (identifiant.autorite().equals(systeme.code())
                                || identifiant.autorite().equals(systeme.codeExterne())))
                        .flatMap(systeme -> registres.porteurs().porteur(contexte,
                                new IdentifiantSource(systeme.id(), identifiant.valeur())).stream()))
                .findFirst().orElseThrow(() -> RefusHl7.erreur(CodeDErreurHl7.IDENTIFIANT_INCONNU, "PID",
                        "Aucun usager de l'établissement ne porte l'un des identifiants reçus en PID-3 pour un système "
                                + "source déclaré : portez-le à la fiche, puis reprenez le message."));
    }
}
