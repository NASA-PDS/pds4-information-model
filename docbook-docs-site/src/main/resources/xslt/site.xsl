<?xml version="1.0" encoding="UTF-8"?>
<!--
  docbook-docs-site : customisation layer for DocBook XSL 1.79.2

  Copyright 2026, California Institute of Technology ("Caltech").
  U.S. Government sponsorship acknowledged.

  All rights reserved.

  Redistribution and use in source and binary forms, with or without
  modification, are permitted provided that the following conditions are met:

  * Redistributions of source code must retain the above copyright notice,
  this list of conditions and the following disclaimer.
  * Redistributions must reproduce the above copyright notice, this list of
  conditions and the following disclaimer in the documentation and/or other
  materials provided with the distribution.
  * Neither the name of Caltech nor its operating division, the Jet Propulsion
  Laboratory, nor the names of its contributors may be used to endorse or
  promote products derived from this software without specific prior written
  permission.

  THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
  AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
  IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
  ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE
  LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
  CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
  SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
  INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
  CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
  ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF THE
  POSSIBILITY OF SUCH DAMAGE.

  This stylesheet imports the UNMODIFIED DocBook XSL 1.79.2 XHTML chunker and adds:
    1. A standards-based chunk writer (XSLT 3.0 xsl:result-document) replacing the
       vendor extensions (exsl:document, saxon:output, redirect:write) that Saxon-HE lacks.
    2. The page frame (header, side pane, content, navigation bars).
    3. A TOC manifest (wh-toc.xml) consumed by the Java presentation and search stages.

  User customisations: write a stylesheet that imports this one (config: presentation.stylesheet).
  It contains no Oxygen code; behaviour was re-implemented from the public DocBook XSL API.
-->
<xsl:stylesheet version="3.0"
    xmlns:xsl="http://www.w3.org/1999/XSL/Transform"
    xmlns:xs="http://www.w3.org/2001/XMLSchema"
    xmlns:d="http://docbook.org/ns/docbook"
    xmlns:wh="urn:x-docbook-docs-site"
    xmlns="http://www.w3.org/1999/xhtml"
    exclude-result-prefixes="xs d wh">

  <xsl:import href="../docbook-xsl-1.79.2/xhtml/chunk.xsl"/>

  <!-- ===================================================================
       Parameters supplied by the generator (see DocBookTransformer.java)
       =================================================================== -->
  <xsl:param name="wh.site.title" select="''"/>
  <xsl:param name="wh.search.enabled" select="'1'"/>
  <xsl:param name="wh.breadcrumbs" select="'1'"/>
  <xsl:param name="wh.theme" select="'legacy'"/>    <!-- legacy | modern -->
  <xsl:param name="wh.custom.css" select="''"/>       <!-- space-separated hrefs -->
  <xsl:param name="wh.logo" select="''"/>             <!-- href or empty -->
  <xsl:param name="wh.header.html" select="''"/>      <!-- trusted XHTML fragment -->
  <xsl:param name="wh.footer.html" select="''"/>      <!-- trusted XHTML fragment -->
  <xsl:param name="wh.base.url" select="''"/>
  <xsl:param name="wh.generator" select="'docbook-docs-site'"/>
  <xsl:param name="wh.toc.filename" select="'wh-toc.xml'"/>
  <xsl:param name="wh.asset.version" select="''"/>    <!-- cache-busting suffix -->

  <!-- DocBook defaults that reproduce the reference (overridable by the generator) -->
  <xsl:param name="chunk.first.sections" select="1"/>
  <xsl:param name="chapter.autolabel" select="0"/>
  <xsl:param name="navig.showtitles" select="0"/>
  <xsl:param name="generate.id.attributes" select="1"/>
  <xsl:param name="chunk.quietly" select="1"/>
  <xsl:param name="chunk.fast" select="1"/>
  <xsl:param name="html.ext" select="'.html'"/>
  <xsl:param name="root.filename" select="'index'"/>
  <xsl:param name="html.stylesheet" select="''"/>
  <xsl:param name="docbook.css.link" select="0"/>
  <xsl:param name="suppress.navigation" select="0"/>
  <xsl:param name="header.rule" select="1"/>
  <xsl:param name="footer.rule" select="1"/>
  <!-- TOCs as <ul> (valid HTML; DocBook's default <dl> has <dt> without <dd>) -->
  <xsl:param name="toc.list.type" select="'ul'"/>
  <!-- Extensions: only table column widths, implemented below in XSLT. All other DocBook XSL
       extensions (Java callouts, line numbering, text insertion, graphic sizing) stay off. -->
  <xsl:param name="use.extensions" select="1"/>
  <xsl:param name="tablecolumns.extension" select="1"/>
  <xsl:param name="callouts.extension" select="0"/>
  <xsl:param name="linenumbering.extension" select="0"/>
  <xsl:param name="textinsert.extension" select="0"/>
  <xsl:param name="graphicsize.extension" select="0"/>
  <xsl:param name="wh.pixels.per.inch" select="96"/>

  <xsl:variable name="wh.title" as="xs:string"
      select="if (normalize-space($wh.site.title)) then normalize-space($wh.site.title)
              else normalize-space(string((/*/d:info/d:title, /*/d:title)[1]))"/>
  <xsl:variable name="wh.v" select="if ($wh.asset.version) then concat('?v=', $wh.asset.version) else ''"/>

  <!-- ===================================================================
       1. Chunk writer
       DocBook XSL 1.x builds child chunks while evaluating the parent chunk's
       content parameter. XSLT 2.0+ forbids xsl:result-document there (XTDE1480),
       so chunks are first emitted as <wh:chunk> markers and written afterwards.
       =================================================================== -->
  <xsl:template name="make-relative-filename">
    <xsl:param name="base.dir" select="'./'"/>
    <xsl:param name="base.name" select="''"/>
    <xsl:value-of select="concat($base.dir, $base.name)"/>
  </xsl:template>

  <xsl:template name="write.chunk">
    <xsl:param name="filename" select="''"/>
    <xsl:param name="content"/>
    <xsl:param name="quiet"/>
    <xsl:param name="suppress-context-node-name"/>
    <xsl:param name="message-prolog"/>
    <xsl:param name="message-epilog"/>
    <xsl:param name="method"/>
    <xsl:param name="encoding"/>
    <xsl:param name="indent"/>
    <xsl:param name="omit-xml-declaration"/>
    <xsl:param name="standalone"/>
    <xsl:param name="doctype-public"/>
    <xsl:param name="doctype-system"/>
    <xsl:param name="media-type"/>
    <xsl:param name="cdata-section-elements"/>
    <wh:chunk href="{$filename}">
      <xsl:sequence select="$content"/>
    </wh:chunk>
  </xsl:template>

  <xsl:template match="/" priority="100">
    <xsl:variable name="tree">
      <xsl:apply-imports/>
    </xsl:variable>
    <xsl:for-each select="$tree//wh:chunk">
      <xsl:variable name="chunk" select="."/>
      <xsl:result-document href="{@href}" method="html" html-version="5"
                           encoding="UTF-8" indent="no" include-content-type="yes">
        <xsl:apply-templates select="node()" mode="wh:strip">
          <xsl:with-param name="wh.levels" tunnel="yes"
              select="wh:heading-levels(.//*[wh:is-heading(.)][ancestor::wh:chunk[1] is $chunk])"/>
        </xsl:apply-templates>
      </xsl:result-document>
    </xsl:for-each>
    <xsl:result-document href="{$wh.toc.filename}" method="xml" indent="yes" encoding="UTF-8">
      <wh:toc title="{$wh.title}">
        <xsl:apply-templates select="/*" mode="wh:toc-root"/>
      </wh:toc>
    </xsl:result-document>
  </xsl:template>

  <xsl:mode name="wh:strip" on-no-match="shallow-copy"/>
  <xsl:template match="wh:chunk" mode="wh:strip"/>

  <!-- ===================================================================
       HTML conformance post-processing (applied while writing each page)
       =================================================================== -->

  <xsl:function name="wh:is-heading" as="xs:boolean">
    <xsl:param name="e" as="element()"/>
    <xsl:sequence select="matches(local-name($e), '^h[1-6]$')"/>
  </xsl:function>

  <xsl:function name="wh:is-admonition-title" as="xs:boolean">
    <xsl:param name="e" as="element()"/>
    <xsl:sequence select="exists($e/parent::*[tokenize(@class) = ('note', 'tip', 'important', 'caution', 'warning')])"/>
  </xsl:function>

  <!-- Heading outline: DocBook XSL uses fixed levels (admonition titles are always <h3>, index
       letters <h3> under an <h1>), which skips levels. Each heading gets the level of its nearest
       ancestor in the outline + 1, using a stack of (original level, effective level).
       Admonition titles nest under the current heading without becoming outline parents.
       Returns map{generate-id(heading): effective level}. -->
  <xsl:function name="wh:heading-levels" as="map(xs:string, xs:integer)">
    <xsl:param name="heads" as="element()*"/>
    <xsl:iterate select="$heads">
      <xsl:param name="origs" as="xs:integer*" select="()"/>
      <xsl:param name="effs" as="xs:integer*" select="()"/>
      <xsl:param name="acc" as="map(xs:string, xs:integer)" select="map{}"/>
      <xsl:on-completion select="$acc"/>
      <xsl:variable name="orig" select="xs:integer(substring(local-name(.), 2))"/>
      <xsl:choose>
        <xsl:when test="wh:is-admonition-title(.)">
          <xsl:next-iteration>
            <xsl:with-param name="acc" select="map:put($acc, generate-id(.), min((6, ($effs[last()], 0)[1] + 1)))"
                xmlns:map="http://www.w3.org/2005/xpath-functions/map"/>
          </xsl:next-iteration>
        </xsl:when>
        <xsl:otherwise>
          <xsl:variable name="keep" select="count($origs[. lt $orig])"/>
          <xsl:variable name="eff" select="min((6, ($effs[$keep], 0)[1] + 1))"/>
          <xsl:next-iteration>
            <xsl:with-param name="origs" select="($origs[position() le $keep], $orig)"/>
            <xsl:with-param name="effs" select="($effs[position() le $keep], $eff)"/>
            <xsl:with-param name="acc" select="map:put($acc, generate-id(.), $eff)"
                xmlns:map="http://www.w3.org/2005/xpath-functions/map"/>
          </xsl:next-iteration>
        </xsl:otherwise>
      </xsl:choose>
    </xsl:iterate>
  </xsl:function>

  <xsl:template match="*[wh:is-heading(.)]" mode="wh:strip">
    <xsl:param name="wh.levels" tunnel="yes" as="map(xs:string, xs:integer)?" select="()"/>
    <xsl:variable name="eff" select="if (exists($wh.levels)) then $wh.levels(generate-id(.)) else ()"/>
    <xsl:element name="{if (exists($eff)) then concat('h', $eff) else local-name()}" namespace="{namespace-uri()}">
      <xsl:apply-templates select="@*, node()" mode="wh:strip"/>
    </xsl:element>
  </xsl:template>

  <!-- <dl> must group each <dt> with a <dd>. DocBook emits dt-only lists (index entries);
       render those as plain lists, and close a trailing dt group with an empty dd. -->
  <xsl:template match="*:dl[not(*:dd)]" mode="wh:strip">
    <xsl:element name="ul" namespace="{namespace-uri()}">
      <xsl:attribute name="class" select="normalize-space(string-join((@class, 'wh-dl'), ' '))"/>
      <xsl:apply-templates select="@* except @class" mode="wh:strip"/>
      <xsl:for-each select="*:dt">
        <xsl:element name="li" namespace="{namespace-uri()}">
          <xsl:apply-templates select="@*, node()" mode="wh:strip"/>
        </xsl:element>
      </xsl:for-each>
    </xsl:element>
  </xsl:template>
  <xsl:template match="*:dl[*:dd][*[last()][self::*:dt]]" mode="wh:strip">
    <xsl:copy copy-namespaces="no">
      <xsl:apply-templates select="@*, node()" mode="wh:strip"/>
      <xsl:element name="dd" namespace="{namespace-uri()}"/>
    </xsl:copy>
  </xsl:template>

  <!-- DocBook footnote separator uses "width:100" (no unit) -->
  <xsl:template match="*:hr/@style[contains(., 'width:100;')]" mode="wh:strip">
    <xsl:attribute name="style" select="replace(., 'width:100;', 'width:100px;')"/>
  </xsl:template>
  <!-- Copy elements without inherited namespace nodes so the internal wh: namespace never leaks -->
  <xsl:template match="*" mode="wh:strip">
    <xsl:copy copy-namespaces="no">
      <xsl:apply-templates select="@*, node()" mode="wh:strip"/>
    </xsl:copy>
  </xsl:template>

  <!-- ===================================================================
       Performance: memoised chunk filenames
       DocBook XSL recomputes a page's filename recursively for every link,
       TOC line and navigation button (~187,000 recursive calls for the PDS4
       sample). Filenames are computed once per chunk into a map and looked up
       for the nearest chunk ancestor. Disabled when dbhtml PIs are present,
       because they can make filenames depend on non-chunk elements.
       =================================================================== -->
  <xsl:variable name="wh.memo.enabled" as="xs:boolean"
      select="number($chunk.fast) != 0 and not(//processing-instruction('dbhtml'))"/>

  <xsl:variable name="wh.chunk.filenames" as="map(xs:string, xs:string)">
    <xsl:map>
      <xsl:if test="$wh.memo.enabled">
        <xsl:for-each select="key('genid', exsl:node-set($chunk.hierarchy)//cf:div/@id)"
            xmlns:exsl="http://exslt.org/common"
            xmlns:cf="http://docbook.sourceforge.net/xmlns/chunkfast/1.0">
          <xsl:map-entry key="generate-id(.)">
            <xsl:variable name="fn">
              <xsl:apply-templates select="." mode="chunk-filename">
                <xsl:with-param name="wh.bypass" select="true()"/>
              </xsl:apply-templates>
            </xsl:variable>
            <xsl:sequence select="string($fn)"/>
          </xsl:map-entry>
        </xsl:for-each>
      </xsl:if>
    </xsl:map>
  </xsl:variable>

  <xsl:template match="*" mode="chunk-filename" priority="10">
    <xsl:param name="wh.bypass" select="false()"/>
    <xsl:variable name="chunk" as="element()?"
        select="if ($wh.bypass or not($wh.memo.enabled)) then ()
                else ancestor-or-self::*[map:contains($wh.chunk.filenames, generate-id(.))][1]"
        xmlns:map="http://www.w3.org/2005/xpath-functions/map"/>
    <xsl:choose>
      <xsl:when test="exists($chunk)">
        <xsl:value-of select="$wh.chunk.filenames(generate-id($chunk))"/>
      </xsl:when>
      <xsl:otherwise>
        <xsl:apply-imports/>
      </xsl:otherwise>
    </xsl:choose>
  </xsl:template>

  <!-- ===================================================================
       Performance: href.target without string-value comparison
       DocBook XSL 1.79.2 (chunk-common.xsl) decides whether a link is in a
       TOC with not($toc-context = .), three times per call. "=" on nodes
       compares string values, so every TOC line serialises the text of the
       whole chapter or book that owns the TOC: cost grows with
       TOC entries x document size (54% of transform time for PDS4 1R00).
       This override is the same algorithm with a node-identity test,
       evaluated once. Output is unchanged.
       =================================================================== -->
  <xsl:template name="href.target">
    <xsl:param name="context" select="."/>
    <xsl:param name="object" select="."/>
    <xsl:param name="toc-context" select="."/>
    <xsl:variable name="in.toc" as="xs:boolean"
        select="not(some $n in $toc-context satisfies $n is .)"/>
    <xsl:variable name="toc-output-dir">
      <xsl:if test="$in.toc">
        <xsl:call-template name="dbhtml-dir">
          <xsl:with-param name="context"
              select="$toc-context/ancestor-or-self::*[processing-instruction('dbhtml')[contains(.,'dir')]][last()]"/>
        </xsl:call-template>
      </xsl:if>
    </xsl:variable>
    <xsl:variable name="linked-file-output-dir">
      <xsl:if test="$in.toc">
        <xsl:call-template name="dbhtml-dir">
          <xsl:with-param name="context"
              select="ancestor-or-self::*[processing-instruction('dbhtml')[contains(.,'dir')]][last()]"/>
        </xsl:call-template>
      </xsl:if>
    </xsl:variable>
    <xsl:variable name="href.to.uri">
      <xsl:call-template name="href.target.uri">
        <xsl:with-param name="object" select="$object"/>
      </xsl:call-template>
    </xsl:variable>
    <xsl:variable name="href.from.uri">
      <xsl:call-template name="href.target.uri">
        <xsl:with-param name="object" select="if ($in.toc) then $toc-context else $context"/>
      </xsl:call-template>
    </xsl:variable>
    <xsl:variable name="href.to">
      <xsl:choose>
        <!-- Linked file and TOC in different dbhtml dirs: keep the full path -->
        <xsl:when test="not($toc-output-dir = $linked-file-output-dir)">
          <xsl:value-of select="$href.to.uri"/>
        </xsl:when>
        <xsl:otherwise>
          <xsl:call-template name="trim.common.uri.paths">
            <xsl:with-param name="uriA" select="$href.to.uri"/>
            <xsl:with-param name="uriB" select="$href.from.uri"/>
            <xsl:with-param name="return" select="'A'"/>
          </xsl:call-template>
        </xsl:otherwise>
      </xsl:choose>
    </xsl:variable>
    <xsl:variable name="href.from">
      <xsl:call-template name="trim.common.uri.paths">
        <xsl:with-param name="uriA" select="$href.to.uri"/>
        <xsl:with-param name="uriB" select="$href.from.uri"/>
        <xsl:with-param name="return" select="'B'"/>
      </xsl:call-template>
    </xsl:variable>
    <xsl:variable name="depth">
      <xsl:call-template name="count.uri.path.depth">
        <xsl:with-param name="filename" select="$href.from"/>
      </xsl:call-template>
    </xsl:variable>
    <xsl:variable name="href">
      <xsl:call-template name="copy-string">
        <xsl:with-param name="string" select="'../'"/>
        <xsl:with-param name="count" select="$depth"/>
      </xsl:call-template>
      <xsl:value-of select="$href.to"/>
    </xsl:variable>
    <xsl:value-of select="$href"/>
  </xsl:template>

  <!-- ===================================================================
       Table column widths (original XSLT implementation of the DocBook XSL
       "adjustColumnWidths" extension contract, which DocBook calls when
       use.extensions and tablecolumns.extension are on).
       CALS colwidth values: "n*" (proportional), absolute lengths
       (pt, pc, in, cm, mm, px), or a sum such as "2*+1in". Empty means "1*".
       - all proportional: percentages of the table (truncated to integers);
       - all absolute: pixel widths;
       - mixed: absolute parts take their share of nominal.table.width, the
         remainder is shared by the proportional parts; output in percent.
       =================================================================== -->
  <xsl:function name="stbl:adjustColumnWidths" as="node()*"
      xmlns:stbl="http://nwalsh.com/xslt/ext/com.nwalsh.saxon.Table">
    <xsl:param name="colgroup" as="item()*"/>
    <xsl:variable name="cols" select="$colgroup/descendant-or-self::*[local-name() = 'col']"/>
    <xsl:variable name="specs" as="map(*)*">
      <xsl:for-each select="$cols">
        <xsl:sequence select="wh:parse-colwidth(string(@width))"/>
      </xsl:for-each>
    </xsl:variable>
    <xsl:variable name="rel-total" select="sum($specs ! ?rel)"/>
    <xsl:variable name="abs-total" select="sum($specs ! ?abs)"/>
    <xsl:variable name="nominal" select="wh:length-to-px(string($nominal.table.width))"/>
    <xsl:variable name="widths" as="xs:string*">
      <xsl:for-each select="$specs">
        <xsl:choose>
          <xsl:when test="$abs-total = 0 and $rel-total &gt; 0">
            <xsl:sequence select="concat(floor(?rel * 100 div $rel-total), '%')"/>
          </xsl:when>
          <xsl:when test="$rel-total = 0">
            <xsl:sequence select="concat(round(?abs), 'px')"/>
          </xsl:when>
          <xsl:otherwise>
            <xsl:variable name="abs-pct" select="min((100, $abs-total * 100 div $nominal))"/>
            <xsl:variable name="pct"
                select="(?abs * 100 div $nominal) + (?rel div $rel-total) * (100 - $abs-pct)"/>
            <xsl:sequence select="concat(floor($pct), '%')"/>
          </xsl:otherwise>
        </xsl:choose>
      </xsl:for-each>
    </xsl:variable>
    <xsl:for-each select="$colgroup/descendant-or-self::*[local-name() = 'colgroup']">
      <xsl:copy>
        <xsl:copy-of select="@*"/>
        <xsl:for-each select="*">
          <xsl:variable name="i" select="position()"/>
          <xsl:copy>
            <xsl:copy-of select="@* except @width"/>
            <xsl:if test="$widths[$i]">
              <xsl:attribute name="width" select="$widths[$i]"/>
            </xsl:if>
            <xsl:copy-of select="node()"/>
          </xsl:copy>
        </xsl:for-each>
      </xsl:copy>
    </xsl:for-each>
  </xsl:function>

  <!-- Parses a CALS colwidth into map{rel: proportional units, abs: pixels} -->
  <xsl:function name="wh:parse-colwidth" as="map(*)">
    <xsl:param name="w" as="xs:string"/>
    <xsl:variable name="parts" select="tokenize(replace(normalize-space($w), '\s', ''), '\+')[. != '']"/>
    <xsl:variable name="rel" as="xs:double*">
      <xsl:for-each select="$parts[contains(., '*')]">
        <xsl:variable name="n" select="substring-before(., '*')"/>
        <xsl:sequence select="if ($n = '') then 1 else if ($n castable as xs:double) then xs:double($n) else 1"/>
      </xsl:for-each>
    </xsl:variable>
    <xsl:variable name="abs" as="xs:double*">
      <xsl:for-each select="$parts[not(contains(., '*'))]">
        <xsl:sequence select="wh:length-to-px(.)"/>
      </xsl:for-each>
    </xsl:variable>
    <xsl:sequence select="if (empty($parts)) then map{'rel': 1, 'abs': 0}
                          else map{'rel': sum($rel), 'abs': sum($abs)}"/>
  </xsl:function>

  <xsl:function name="wh:length-to-px" as="xs:double">
    <xsl:param name="len" as="xs:string"/>
    <xsl:variable name="num" select="replace($len, '[a-zA-Z%]+$', '')"/>
    <xsl:variable name="unit" select="lower-case(replace($len, '^[0-9.+-]+', ''))"/>
    <xsl:variable name="v" select="if ($num castable as xs:double) then xs:double($num) else 0"/>
    <xsl:variable name="ppi" select="number($wh.pixels.per.inch)"/>
    <xsl:sequence select="
        if ($unit = 'in') then $v * $ppi
        else if ($unit = 'cm') then $v * $ppi div 2.54
        else if ($unit = 'mm') then $v * $ppi div 25.4
        else if ($unit = 'pt') then $v * $ppi div 72
        else if ($unit = 'pc') then $v * $ppi div 6
        else if ($unit = 'em') then $v * 16
        else $v"/>
  </xsl:function>

  <!-- ===================================================================
       EXSLT sets functions used by DocBook XSL's "unwrap.p" HTML cleanup
       (moves block elements such as tables out of <p>, which HTML forbids).
       Saxon-HE does not provide them; implemented per http://exslt.org/set/
       =================================================================== -->
  <xsl:function name="set:leading" as="node()*" xmlns:set="http://exslt.org/sets">
    <xsl:param name="ns1" as="node()*"/>
    <xsl:param name="ns2" as="node()*"/>
    <xsl:variable name="first" select="($ns2/.)[1]"/>
    <xsl:sequence select="if (empty($ns2)) then $ns1/.
                          else if (empty($ns1 intersect $first)) then ()
                          else ($ns1/.)[. &lt;&lt; $first]"/>
  </xsl:function>

  <xsl:function name="set:trailing" as="node()*" xmlns:set="http://exslt.org/sets">
    <xsl:param name="ns1" as="node()*"/>
    <xsl:param name="ns2" as="node()*"/>
    <xsl:variable name="first" select="($ns2/.)[1]"/>
    <xsl:sequence select="if (empty($ns2)) then $ns1/.
                          else if (empty($ns1 intersect $first)) then ()
                          else ($ns1/.)[. &gt;&gt; $first]"/>
  </xsl:function>

  <!-- One generator meta element naming both this tool and DocBook XSL -->
  <xsl:template name="head.content.generator">
    <xsl:param name="node" select="."/>
    <meta name="generator" content="{$wh.generator} (DocBook {$DistroTitle} V{$VERSION})"/>
  </xsl:template>

  <!-- ===================================================================
       2. TOC manifest: every chunked element, in document order
       =================================================================== -->
  <xsl:template match="*" mode="wh:toc-root">
    <xsl:attribute name="href">
      <xsl:call-template name="href.target"><xsl:with-param name="object" select="."/></xsl:call-template>
    </xsl:attribute>
    <xsl:apply-templates select="*" mode="wh:toc"/>
  </xsl:template>

  <xsl:template match="*" mode="wh:toc">
    <xsl:variable name="is.chunk"><xsl:call-template name="chunk"/></xsl:variable>
    <xsl:choose>
      <xsl:when test="$is.chunk = '1'">
        <xsl:variable name="title"><xsl:apply-templates select="." mode="object.title.markup"/></xsl:variable>
        <wh:entry>
          <xsl:attribute name="href">
            <xsl:call-template name="href.target"><xsl:with-param name="object" select="."/></xsl:call-template>
          </xsl:attribute>
          <xsl:attribute name="title" select="normalize-space(replace(string($title), '&#x200B;', ''))"/>
          <xsl:attribute name="kind" select="local-name()"/>
          <xsl:if test="@xml:id"><xsl:attribute name="xml:id" select="@xml:id"/></xsl:if>
          <xsl:apply-templates select="*" mode="wh:toc"/>
        </wh:entry>
      </xsl:when>
      <xsl:otherwise>
        <xsl:apply-templates select="*" mode="wh:toc"/>
      </xsl:otherwise>
    </xsl:choose>
  </xsl:template>

  <!-- SVG images: DocBook emits <object type="image/svg+xml"> without a text alternative. Keep its
       output and give the object role="img" and the mediaobject's alt text as its name. -->
  <xsl:template match="d:imagedata[@format = 'SVG']">
    <xsl:variable name="out"><xsl:apply-imports/></xsl:variable>
    <xsl:variable name="media" select="(ancestor::d:mediaobject | ancestor::d:inlinemediaobject)[last()]"/>
    <xsl:variable name="alt" select="normalize-space(string(($media/d:alt, $media/d:textobject[d:phrase][1]/d:phrase)[1]))"/>
    <xsl:apply-templates select="$out" mode="wh:svg-alt">
      <xsl:with-param name="alt" select="$alt" tunnel="yes"/>
    </xsl:apply-templates>
  </xsl:template>

  <xsl:template match="@* | node()" mode="wh:svg-alt">
    <xsl:copy><xsl:apply-templates select="@* | node()" mode="wh:svg-alt"/></xsl:copy>
  </xsl:template>

  <xsl:template match="*:object[@type = 'image/svg+xml']" mode="wh:svg-alt">
    <xsl:param name="alt" tunnel="yes"/>
    <xsl:copy>
      <xsl:apply-templates select="@*" mode="wh:svg-alt"/>
      <xsl:if test="$alt != '' and not(@aria-label)">
        <xsl:attribute name="role">img</xsl:attribute>
        <xsl:attribute name="aria-label" select="$alt"/>
      </xsl:if>
      <xsl:apply-templates select="node()" mode="wh:svg-alt"/>
    </xsl:copy>
  </xsl:template>

  <!-- ===================================================================
       3. Page frame
       =================================================================== -->
  <xsl:template name="chunk-element-content">
    <xsl:param name="prev"/>
    <xsl:param name="next"/>
    <xsl:param name="nav.context"/>
    <xsl:param name="content">
      <xsl:apply-imports/>
    </xsl:param>

    <xsl:variable name="this.href">
      <xsl:call-template name="href.target"><xsl:with-param name="object" select="."/></xsl:call-template>
    </xsl:variable>

    <html lang="{(/*/@xml:lang, 'en')[1]}">
      <xsl:call-template name="html.head">
        <xsl:with-param name="prev" select="$prev"/>
        <xsl:with-param name="next" select="$next"/>
      </xsl:call-template>
      <body class="wh-page" data-wh-page="{$this.href}">
        <a class="wh-skip" href="#wh-content">Skip to content</a>
        <xsl:call-template name="wh.header">
          <xsl:with-param name="prev" select="$prev"/>
          <xsl:with-param name="next" select="$next"/>
        </xsl:call-template>
        <div id="wh-layout">
          <xsl:call-template name="wh.sidebar"/>
          <!-- aria-value*: side-pane width in percent of the window (updated by site.js) -->
          <div id="wh-splitter" role="separator" aria-orientation="vertical"
               aria-label="Resize navigation" tabindex="0"
               aria-valuemin="10" aria-valuemax="70" aria-valuenow="25"></div>
          <xsl:choose>
            <xsl:when test="$wh.theme = 'modern'">
              <!-- Modern frame: breadcrumb and Prev/Up/Next sit above the content pane -->
              <div id="wh-main-column">
                <xsl:call-template name="wh.product.toolbar">
                  <xsl:with-param name="prev" select="$prev"/>
                  <xsl:with-param name="next" select="$next"/>
                </xsl:call-template>
                <xsl:call-template name="wh.main">
                  <xsl:with-param name="prev" select="$prev"/>
                  <xsl:with-param name="next" select="$next"/>
                  <xsl:with-param name="nav.context" select="$nav.context"/>
                  <xsl:with-param name="content" select="$content"/>
                </xsl:call-template>
              </div>
            </xsl:when>
            <xsl:otherwise>
              <xsl:call-template name="wh.main">
                <xsl:with-param name="prev" select="$prev"/>
                <xsl:with-param name="next" select="$next"/>
                <xsl:with-param name="nav.context" select="$nav.context"/>
                <xsl:with-param name="content" select="$content"/>
              </xsl:call-template>
            </xsl:otherwise>
          </xsl:choose>
        </div>
      </body>
    </html>
  </xsl:template>

  <!-- The topic pane: DocBook navigation bars (hidden by CSS), the topic, the footer -->
  <xsl:template name="wh.main">
    <xsl:param name="prev"/>
    <xsl:param name="next"/>
    <xsl:param name="nav.context"/>
    <xsl:param name="content"/>
    <!-- tabindex 0: the topic pane scrolls, so keyboard users must be able to focus it -->
    <main id="wh-content" tabindex="0">
      <xsl:call-template name="header.navigation">
        <xsl:with-param name="prev" select="$prev"/>
        <xsl:with-param name="next" select="$next"/>
        <xsl:with-param name="nav.context" select="$nav.context"/>
      </xsl:call-template>
      <xsl:copy-of select="$content"/>
      <xsl:call-template name="footer.navigation">
        <xsl:with-param name="prev" select="$prev"/>
        <xsl:with-param name="next" select="$next"/>
        <xsl:with-param name="nav.context" select="$nav.context"/>
      </xsl:call-template>
      <xsl:call-template name="wh.footer"/>
    </main>
  </xsl:template>

  <!-- Extra <head> content: viewport, styles, scripts -->
  <xsl:template name="user.head.content">
    <meta name="viewport" content="width=device-width, initial-scale=1"/>
    <xsl:if test="$wh.theme = 'modern'">
      <!-- Not deferred: applies a stored Light/Dark choice before the first paint -->
      <script src="js/theme-init.js{$wh.v}"></script>
    </xsl:if>
    <xsl:if test="$wh.base.url != ''">
      <xsl:variable name="href">
        <xsl:call-template name="href.target"><xsl:with-param name="object" select="."/></xsl:call-template>
      </xsl:variable>
      <link rel="canonical" href="{concat(replace($wh.base.url, '/?$', '/'), $href)}"/>
    </xsl:if>
    <link rel="stylesheet" href="css/site.css{$wh.v}"/>
    <xsl:if test="$wh.theme = 'modern'">
      <link rel="stylesheet" href="css/theme-modern.css{$wh.v}"/>
    </xsl:if>
    <link rel="stylesheet" href="css/print.css{$wh.v}" media="print"/>
    <xsl:for-each select="tokenize(normalize-space($wh.custom.css), ' ')[. != '']">
      <link rel="stylesheet" href="{.}"/>
    </xsl:for-each>
    <script src="js/toc-data.js{$wh.v}" defer="defer"></script>
    <xsl:if test="$wh.search.enabled = '1'">
      <script src="search/search.js{$wh.v}" defer="defer"></script>
    </xsl:if>
    <script src="js/site.js{$wh.v}" defer="defer"></script>
  </xsl:template>

  <xsl:template name="wh.header">
    <xsl:param name="prev"/>
    <xsl:param name="next"/>
    <header id="wh-header">
      <div id="wh-title-bar">
        <xsl:if test="$wh.theme = 'modern'">
          <!-- Opens the side pane as a drawer on narrow screens; hidden on wide ones (CSS) -->
          <button type="button" id="wh-menu" class="wh-icon-button" aria-controls="wh-sidebar"
                  aria-expanded="false" aria-label="Show table of contents" title="Table of contents"></button>
        </xsl:if>
        <xsl:if test="$wh.logo != ''">
          <img id="wh-logo" src="{$wh.logo}" alt=""/>
        </xsl:if>
        <xsl:if test="$wh.header.html != ''">
          <div id="wh-header-custom"><xsl:sequence select="parse-xml-fragment($wh.header.html)"/></div>
        </xsl:if>
        <h1 id="wh-product-title"><a href="{$root.filename}{$html.ext}"><xsl:value-of select="$wh.title"/></a></h1>
        <div id="wh-tools">
          <xsl:if test="$wh.search.enabled = '1'">
            <form id="searchForm" class="wh-search-form" role="search" action="#" method="get">
              <label class="wh-visually-hidden" for="textToSearch">Search</label>
              <input type="search" id="textToSearch" name="q" class="textToSearch" size="30"
                     placeholder="Search" autocomplete="off"/>
            </form>
          </xsl:if>
          <xsl:if test="$wh.theme = 'modern'">
            <button type="button" id="wh-color-scheme" class="wh-icon-button" title="Colour scheme: System"
                    aria-label="Colour scheme: System"></button>
          </xsl:if>
          <button type="button" id="wh-print" class="wh-icon-button" title="Print this page" aria-label="Print this page"></button>
        </div>
      </div>
      <xsl:if test="$wh.theme != 'modern'">
        <div id="wh-toolbar">
          <xsl:call-template name="wh.tabs"/>
          <xsl:call-template name="wh.product.toolbar">
            <xsl:with-param name="prev" select="$prev"/>
            <xsl:with-param name="next" select="$next"/>
          </xsl:call-template>
        </div>
      </xsl:if>
    </header>
  </xsl:template>

  <!-- Content / Search Results tabs: in the header toolbar (legacy) or atop the side pane (modern) -->
  <xsl:template name="wh.tabs">
    <div id="wh-tabs" role="tablist" aria-label="Navigation">
      <button type="button" role="tab" id="wh-tab-content" aria-controls="wh-toc-panel" aria-selected="true">Content</button>
      <xsl:if test="$wh.search.enabled = '1'">
        <button type="button" role="tab" id="wh-tab-search" aria-controls="wh-search-panel" aria-selected="false" hidden="hidden">Search Results</button>
      </xsl:if>
    </div>
  </xsl:template>

  <!-- Breadcrumb and Prev / Up / Next: in the header toolbar (legacy) or above the content (modern) -->
  <xsl:template name="wh.product.toolbar">
    <xsl:param name="prev"/>
    <xsl:param name="next"/>
    <div id="wh-product-toolbar">
      <nav id="wh-breadcrumb" aria-label="Breadcrumb"></nav>
      <nav id="wh-navigation-links" aria-label="Topic navigation">
        <xsl:call-template name="wh.nav.link">
          <xsl:with-param name="target" select="$prev"/>
          <xsl:with-param name="class" select="'wh-nav-prev'"/>
          <xsl:with-param name="direction" select="'prev'"/>
          <xsl:with-param name="key" select="'p'"/>
        </xsl:call-template>
        <xsl:call-template name="wh.nav.link">
          <xsl:with-param name="target" select="parent::*[not(generate-id(.) = generate-id(/*[1]))]"/>
          <xsl:with-param name="class" select="'wh-nav-up'"/>
          <xsl:with-param name="direction" select="'up'"/>
          <xsl:with-param name="key" select="'u'"/>
        </xsl:call-template>
        <xsl:call-template name="wh.nav.link">
          <xsl:with-param name="target" select="$next"/>
          <xsl:with-param name="class" select="'wh-nav-next'"/>
          <xsl:with-param name="direction" select="'next'"/>
          <xsl:with-param name="key" select="'n'"/>
        </xsl:call-template>
      </nav>
    </div>
  </xsl:template>

  <!-- Header navigation link: localised DocBook label (Prev/Up/Next) with access key -->
  <xsl:template name="wh.nav.link">
    <xsl:param name="target"/>
    <xsl:param name="class"/>
    <xsl:param name="direction"/>
    <xsl:param name="key"/>
    <xsl:if test="count($target) &gt; 0">
      <a class="wh-nav {$class}" accesskey="{$key}">
        <xsl:attribute name="href">
          <xsl:call-template name="href.target"><xsl:with-param name="object" select="$target"/></xsl:call-template>
        </xsl:attribute>
        <xsl:call-template name="navig.content"><xsl:with-param name="direction" select="$direction"/></xsl:call-template>
      </a>
    </xsl:if>
  </xsl:template>

  <xsl:template name="wh.sidebar">
    <nav id="wh-sidebar" aria-label="Table of contents">
      <xsl:if test="$wh.theme = 'modern'">
        <xsl:call-template name="wh.tabs"/>
      </xsl:if>
      <div id="wh-toc-panel" role="tabpanel" aria-labelledby="wh-tab-content">
        <div id="wh-toc-tools">
          <button type="button" id="wh-collapse-all" class="wh-icon-button" title="Collapse all" aria-label="Collapse all"></button>
          <button type="button" id="wh-expand-all" class="wh-icon-button" title="Expand all" aria-label="Expand all"></button>
        </div>
        <div id="wh-toc">
          <noscript>
            <p class="wh-noscript">JavaScript is required for the navigation tree.
              The <a href="{$root.filename}{$html.ext}">table of contents</a> is available without it.</p>
          </noscript>
        </div>
      </div>
      <xsl:if test="$wh.search.enabled = '1'">
        <div id="wh-search-panel" role="tabpanel" aria-labelledby="wh-tab-search" hidden="hidden">
          <div id="wh-search-status" role="status" aria-live="polite"></div>
          <ol id="wh-search-results"></ol>
        </div>
      </xsl:if>
    </nav>
  </xsl:template>

  <xsl:template name="wh.footer">
    <footer class="wh-footer">
      <xsl:choose>
        <xsl:when test="$wh.footer.html != ''">
          <xsl:sequence select="parse-xml-fragment($wh.footer.html)"/>
        </xsl:when>
        <xsl:otherwise/>
      </xsl:choose>
    </footer>
  </xsl:template>

  <!-- ===================================================================
       4. Navigation bars (class names follow the Oxygen-built reference site)
       =================================================================== -->
  <xsl:template name="header.navigation">
    <xsl:param name="prev" select="/d:foo"/>
    <xsl:param name="next" select="/d:foo"/>
    <xsl:param name="nav.context"/>
    <div class="navheader">
      <xsl:if test="number($suppress.navigation) = 0 and number($suppress.header.navigation) = 0">
        <div class="wh-navbar">
          <span class="navprev">
            <xsl:if test="count($prev) &gt; 0">
              <a>
                <xsl:attribute name="href">
                  <xsl:call-template name="href.target"><xsl:with-param name="object" select="$prev"/></xsl:call-template>
                </xsl:attribute>
                <xsl:call-template name="navig.content"><xsl:with-param name="direction" select="'prev'"/></xsl:call-template>
              </a>
            </xsl:if>
          </span>
          <span class="wh-navtitle">
            <xsl:if test="number($navig.showtitles) != 0">
              <xsl:apply-templates select="." mode="object.title.markup"/>
            </xsl:if>
          </span>
          <span class="navnext">
            <xsl:if test="count($next) &gt; 0">
              <a>
                <xsl:attribute name="href">
                  <xsl:call-template name="href.target"><xsl:with-param name="object" select="$next"/></xsl:call-template>
                </xsl:attribute>
                <xsl:call-template name="navig.content"><xsl:with-param name="direction" select="'next'"/></xsl:call-template>
              </a>
            </xsl:if>
          </span>
        </div>
      </xsl:if>
      <xsl:if test="number($header.rule) != 0"><hr/></xsl:if>
    </div>
  </xsl:template>

  <xsl:template name="footer.navigation">
    <xsl:param name="prev" select="/d:foo"/>
    <xsl:param name="next" select="/d:foo"/>
    <xsl:param name="nav.context"/>
    <xsl:variable name="home" select="/*[1]"/>
    <xsl:variable name="up" select="parent::*"/>
    <xsl:if test="number($suppress.navigation) = 0 and number($suppress.footer.navigation) = 0">
      <div class="navfooter">
        <xsl:if test="number($footer.rule) != 0"><hr/></xsl:if>
        <div class="wh-navbar">
          <span class="navprev">
            <xsl:if test="count($prev) &gt; 0">
              <a>
                <xsl:attribute name="href">
                  <xsl:call-template name="href.target"><xsl:with-param name="object" select="$prev"/></xsl:call-template>
                </xsl:attribute>
                <xsl:call-template name="navig.content"><xsl:with-param name="direction" select="'prev'"/></xsl:call-template>
              </a>
            </xsl:if>
          </span>
          <span class="navup">
            <xsl:if test="count($up) &gt; 0 and generate-id($up) != generate-id($home)">
              <a>
                <xsl:attribute name="href">
                  <xsl:call-template name="href.target"><xsl:with-param name="object" select="$up"/></xsl:call-template>
                </xsl:attribute>
                <xsl:call-template name="navig.content"><xsl:with-param name="direction" select="'up'"/></xsl:call-template>
              </a>
            </xsl:if>
          </span>
          <span class="navnext">
            <xsl:if test="count($next) &gt; 0">
              <a>
                <xsl:attribute name="href">
                  <xsl:call-template name="href.target"><xsl:with-param name="object" select="$next"/></xsl:call-template>
                </xsl:attribute>
                <xsl:call-template name="navig.content"><xsl:with-param name="direction" select="'next'"/></xsl:call-template>
              </a>
            </xsl:if>
          </span>
        </div>
        <xsl:if test="generate-id($home) != generate-id(.)">
          <div class="wh-navbar wh-navbar-home">
            <span class="navhome">
              <a accesskey="h">
                <xsl:attribute name="href">
                  <xsl:call-template name="href.target"><xsl:with-param name="object" select="$home"/></xsl:call-template>
                </xsl:attribute>
                <xsl:call-template name="navig.content"><xsl:with-param name="direction" select="'home'"/></xsl:call-template>
              </a>
            </span>
          </div>
        </xsl:if>
      </div>
    </xsl:if>
  </xsl:template>

</xsl:stylesheet>
