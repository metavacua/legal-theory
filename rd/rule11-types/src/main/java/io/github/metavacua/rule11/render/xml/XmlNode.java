package io.github.metavacua.rule11.render.xml;

/** A node of the XML that a renderer builds before it is written: an element or a piece of text. */
public sealed interface XmlNode permits XmlElement, XmlText {
}
