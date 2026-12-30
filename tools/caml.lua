-- pandoc Lua filter for the Legislature's CAML sections, used by tools/pandoc_md.py (pandoc 3.1.3, html -> gfm).
-- Pass 1: an en space, em space or fraction slash that is the section's own text is written <span>&#x2002;</span>
--         (and &#x2003;, &#x2044;), so it stays distinct from the markup below.
-- Pass 2: the empty spans of class EnSpace and EmSpace become U+2002 and U+2003; a caml-fraction span (made by
--         tools/pandoc_md.py from caml:Fraction) becomes numerator U+2044 denominator; a line break is written
--         <br/> so a paragraph stays on one line; a <pre class="caml-raw"> block is written as it is, as raw HTML.
-- Pass 3: a paragraph that starts with "-" gets it written "\-". pandoc 3.1.3's gfm writer leaves "---" and
--         "-----" at the start of a line unescaped, which Markdown reads as a thematic break (<hr>), not text.

local LITERAL = {["\u{2002}"] = "&#x2002;", ["\u{2003}"] = "&#x2003;", ["\u{2044}"] = "&#x2044;"}

local function split_literals(text)
  local out, buf = {}, {}
  for _, code in utf8.codes(text) do
    local ch = utf8.char(code)
    if LITERAL[ch] then
      if #buf > 0 then table.insert(out, pandoc.Str(table.concat(buf))); buf = {} end
      table.insert(out, pandoc.RawInline("gfm", "<span>" .. LITERAL[ch] .. "</span>"))
    else
      table.insert(buf, ch)
    end
  end
  if #buf > 0 then table.insert(out, pandoc.Str(table.concat(buf))) end
  return out
end

local function only_class(el, name)
  return #el.classes == 1 and el.classes[1] == name and #el.attributes == 0 and el.identifier == ""
end

return {
  {
    Str = function(s) return split_literals(s.text) end,
  },
  {
    Span = function(sp)
      if only_class(sp, "EnSpace") and #sp.content == 0 then return pandoc.Str("\u{2002}") end
      if only_class(sp, "EmSpace") and #sp.content == 0 then return pandoc.Str("\u{2003}") end
      if only_class(sp, "caml-fraction") then
        local c = sp.content
        if #c ~= 2 or c[1].t ~= "Superscript" or c[2].t ~= "Subscript" then
          error("caml-fraction span without numerator and denominator")
        end
        return {c[1], pandoc.Str("\u{2044}"), c[2]}
      end
    end,
    LineBreak = function() return pandoc.RawInline("gfm", "<br/>") end,
    CodeBlock = function(cb)
      if only_class(cb, "caml-raw") then return pandoc.RawBlock("gfm", cb.text) end
      error("code block not made by tools/pandoc_md.py")
    end,
  },
  {
    Para = function(para)
      local first = para.content[1]
      if first and first.t == "Str" and first.text:sub(1, 1) == "-" then
        local rest = first.text:sub(2)
        local out = {pandoc.RawInline("gfm", "\\-")}
        if rest ~= "" then table.insert(out, pandoc.Str(rest)) end
        for i = 2, #para.content do table.insert(out, para.content[i]) end
        return pandoc.Para(out)
      end
    end,
  },
}
