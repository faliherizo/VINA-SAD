package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;

/**
 * Borne territoriale du dossier (QR-06, US-600, ADR-0197) : refuse de lire ou d'alimenter le dossier
 * d'un usager qui réside hors des territoires de la personne, quand l'établissement l'a réglé ainsi.
 *
 * <p>Elle ne s'ajoute qu'à la portée d'équipe : c'est la portée du dossier qui l'appelle, et seulement
 * pour une permission tenue d'un rôle limité à l'équipe.
 */
@FunctionalInterface
public interface BorneTerritorialeDuDossier {

    void exiger(ContexteAutorisation contexte, IdentifiantUsager usager);
}
