// Le code à six chiffres d'une application d'authentification (RFC 6238 : HMAC-SHA1, pas de 30 secondes), calculé
// comme le font Microsoft Authenticator et Google Authenticator, à partir de la clé en base 32 (SECRET) que la
// préparation a inscrite au serveur. Maestro n'a ni bibliothèque ni module cryptographique : SHA-1 est écrit ici.
// Rend output.code. INSTANT (secondes depuis l'époque), facultatif, ne sert qu'aux essais du calcul lui-même.

function base32(texte) {
  var alphabet = 'ABCDEFGHIJKLMNOPQRSTUVWXYZ234567';
  var propre = texte.replace(/[\s=-]/g, '').toUpperCase();
  var octets = [];
  var tampon = 0;
  var bits = 0;
  for (var i = 0; i < propre.length; i++) {
    var valeur = alphabet.indexOf(propre.charAt(i));
    if (valeur < 0) throw new Error('Clé en base 32 invalide');
    tampon = (tampon << 5) | valeur;
    bits += 5;
    if (bits >= 8) {
      octets.push((tampon >>> (bits - 8)) & 0xff);
      bits -= 8;
    }
  }
  return octets;
}

function rotation(x, n) {
  return ((x << n) | (x >>> (32 - n))) >>> 0;
}

function sha1(octets) {
  var message = octets.slice();
  var longueurEnBits = octets.length * 8;
  message.push(0x80);
  while (message.length % 64 !== 56) message.push(0);
  for (var d = 7; d >= 0; d--) message.push(d >= 4 ? 0 : (longueurEnBits >>> (d * 8)) & 0xff);
  var h = [0x67452301, 0xefcdab89, 0x98badcfe, 0x10325476, 0xc3d2e1f0];
  for (var bloc = 0; bloc < message.length; bloc += 64) {
    var w = [];
    for (var t = 0; t < 16; t++) {
      var j = bloc + t * 4;
      w[t] = ((message[j] << 24) | (message[j + 1] << 16) | (message[j + 2] << 8) | message[j + 3]) >>> 0;
    }
    for (t = 16; t < 80; t++) w[t] = rotation(w[t - 3] ^ w[t - 8] ^ w[t - 14] ^ w[t - 16], 1);
    var a = h[0], b = h[1], c = h[2], e4 = h[3], e = h[4];
    for (t = 0; t < 80; t++) {
      var f, k;
      if (t < 20) { f = (b & c) | (~b & e4); k = 0x5a827999; }
      else if (t < 40) { f = b ^ c ^ e4; k = 0x6ed9eba1; }
      else if (t < 60) { f = (b & c) | (b & e4) | (c & e4); k = 0x8f1bbcdc; }
      else { f = b ^ c ^ e4; k = 0xca62c1d6; }
      var temp = (rotation(a, 5) + (f >>> 0) + e + k + w[t]) >>> 0;
      e = e4; e4 = c; c = rotation(b, 30); b = a; a = temp;
    }
    h[0] = (h[0] + a) >>> 0; h[1] = (h[1] + b) >>> 0; h[2] = (h[2] + c) >>> 0;
    h[3] = (h[3] + e4) >>> 0; h[4] = (h[4] + e) >>> 0;
  }
  var sortie = [];
  for (var i = 0; i < 5; i++) sortie.push((h[i] >>> 24) & 0xff, (h[i] >>> 16) & 0xff, (h[i] >>> 8) & 0xff, h[i] & 0xff);
  return sortie;
}

function hmacSha1(cle, message) {
  var bloc = cle.length > 64 ? sha1(cle) : cle.slice();
  while (bloc.length < 64) bloc.push(0);
  var interieur = bloc.map(function (o) { return o ^ 0x36; }).concat(message);
  var exterieur = bloc.map(function (o) { return o ^ 0x5c; });
  return sha1(exterieur.concat(sha1(interieur)));
}

function codeTotp(secret, secondes, chiffres) {
  var pas = Math.floor(secondes / 30);
  var compteur = [];
  for (var i = 7; i >= 0; i--) compteur.push(i >= 4 ? Math.floor(pas / 4294967296) >>> ((i - 4) * 8) & 0xff : (pas >>> (i * 8)) & 0xff);
  var empreinte = hmacSha1(base32(secret), compteur);
  var decalage = empreinte[19] & 0x0f;
  var binaire = ((empreinte[decalage] & 0x7f) << 24) | (empreinte[decalage + 1] << 16)
    | (empreinte[decalage + 2] << 8) | empreinte[decalage + 3];
  var code = String(binaire % Math.pow(10, chiffres));
  while (code.length < chiffres) code = '0' + code;
  return code;
}

var instant = typeof INSTANT !== 'undefined' && INSTANT ? Number(INSTANT) : Date.now() / 1000;
// Un code qui expire dans les trois secondes partirait périmé : on attend le pas suivant.
if (typeof INSTANT === 'undefined' || !INSTANT) {
  while (30 - (Math.floor(Date.now() / 1000) % 30) < 4) { /* attente active : Maestro n'a pas de minuterie */ }
  instant = Date.now() / 1000;
}
output.code = codeTotp(SECRET, instant, typeof CHIFFRES !== 'undefined' && CHIFFRES ? Number(CHIFFRES) : 6);
