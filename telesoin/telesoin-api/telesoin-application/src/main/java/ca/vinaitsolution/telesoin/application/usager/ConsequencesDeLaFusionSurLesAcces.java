package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.identite.ComptesAuxDossiersFusionnes;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.DoublonDUsagers;
import ca.vinaitsolution.telesoin.domain.usager.ReseauDesFusions;
import java.util.HashSet;
import java.util.Set;

/**
 * Les conséquences d'une fusion sur les comptes d'usager et les consentements (US-647, ADR-0244). Les deux côtés de
 * la fusion se lisent au réseau tel qu'il était <em>avant</em> elle : le dossier conservé mène au dernier conservé de
 * sa chaîne, et chaque côté emporte les dossiers déjà versés en lui.
 */
public class ConsequencesDeLaFusionSurLesAcces implements ConsequencesDeLaFusion {

    private final LectureDuReseauDesFusions reseau;
    private final ComptesALaFusion comptes;
    private final ConsentementsALaFusion consentements;

    public ConsequencesDeLaFusionSurLesAcces(LectureDuReseauDesFusions reseau, ComptesALaFusion comptes,
                                             ConsentementsALaFusion consentements) {
        this.reseau = reseau;
        this.comptes = comptes;
        this.consentements = consentements;
    }

    @Override
    public Effet fusionner(ContexteAutorisation contexte, DoublonDUsagers fusionne) {
        ReseauDesFusions avant = sans(fusionne, reseau.autourDe(contexte, fusionne.conserve()));
        IdentifiantUsager conserve = avant.conserveDe(fusionne.conserve());
        ComptesAuxDossiersFusionnes.Cotes cotes = new ComptesAuxDossiersFusionnes.Cotes(cote(avant, conserve),
                cote(avant, fusionne.verse()));
        ComptesALaFusion.Effet surLesComptes = comptes.appliquer(contexte, fusionne.identifiant(), cotes);
        int reportes = consentements.reporter(contexte, fusionne.identifiant(), fusionne.verse(), conserve);
        return new Effet(surLesComptes.effet(), reportes, surLesComptes.courrielsRemis());
    }

    @Override
    public Effet annuler(ContexteAutorisation contexte, DoublonDUsagers annule) {
        comptes.retablir(contexte, annule.identifiant());
        consentements.retablir(contexte, annule.identifiant());
        return constatee(contexte, annule);
    }

    @Override
    public Effet constatee(ContexteAutorisation contexte, DoublonDUsagers doublon) {
        if (doublon.decisions().stream().noneMatch(decision -> decision.etat() == DoublonDUsagers.Etat.FUSIONNE)) {
            return Effet.AUCUN;
        }
        return new Effet(comptes.constate(contexte, doublon.identifiant()),
                consentements.reportes(contexte, doublon.identifiant()), 0);
    }

    /** Le réseau sans cette fusion : tel qu'il était avant qu'elle soit décidée. */
    private static ReseauDesFusions sans(DoublonDUsagers fusionne, ReseauDesFusions lu) {
        return new ReseauDesFusions(lu.fusions().stream()
                .filter(doublon -> !doublon.identifiant().equals(fusionne.identifiant())).toList());
    }

    /** Un dossier et ceux qui y sont versés, en identités métier. */
    private static Set<String> cote(ReseauDesFusions avant, IdentifiantUsager dossier) {
        Set<String> cote = new HashSet<>(Set.of(dossier.toString()));
        avant.versesDans(dossier).forEach(verse -> cote.add(verse.toString()));
        return cote;
    }
}
