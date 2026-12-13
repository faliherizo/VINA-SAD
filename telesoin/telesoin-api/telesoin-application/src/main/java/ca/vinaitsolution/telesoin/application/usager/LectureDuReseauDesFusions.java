package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.usager.DepotDoublonsDUsagers;
import ca.vinaitsolution.telesoin.domain.usager.DoublonDUsagers;
import ca.vinaitsolution.telesoin.domain.usager.ReseauDesFusions;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Le réseau des fusions qui touchent un dossier (critère 19.7, ADR-0243), lu de proche en proche par le dépôt des
 * doublons, borné à {@value #DOSSIERS_AU_PLUS} dossiers. Une seule lecture pour la consultation de la fusion, la
 * session de l'usager et les comptes à la fusion (US-647) : trois lectures auraient fini par ne plus suivre les mêmes
 * chaînes.
 */
public class LectureDuReseauDesFusions {

    /** Au plus autant de dossiers parcourus dans un réseau de fusions : un réseau plus grand est une anomalie. */
    static final int DOSSIERS_AU_PLUS = 50;

    private final DepotDoublonsDUsagers doublons;

    public LectureDuReseauDesFusions(DepotDoublonsDUsagers doublons) {
        this.doublons = doublons;
    }

    /** Le réseau des fusions en vigueur autour de ce dossier. */
    public ReseauDesFusions autourDe(ContexteAutorisation contexte, IdentifiantUsager dossier) {
        Set<IdentifiantUsager> lus = new HashSet<>();
        Set<DoublonDUsagers> fusions = new HashSet<>();
        Deque<IdentifiantUsager> aLire = new ArrayDeque<>(List.of(dossier));
        while (!aLire.isEmpty() && lus.size() < DOSSIERS_AU_PLUS) {
            IdentifiantUsager courant = aLire.poll();
            if (lus.add(courant)) {
                ReseauDesFusions autour = new ReseauDesFusions(doublons.quiNomment(contexte, courant));
                fusions.addAll(autour.fusions());
                aLire.addAll(autour.voisinsDe(courant));
            }
        }
        return new ReseauDesFusions(new ArrayList<>(fusions));
    }
}
