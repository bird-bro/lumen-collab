package org.birdbro.lumen.system.setting.mapper;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.sql.Types;

import com.baomidou.mybatisplus.extension.handlers.JacksonTypeHandler;
import org.apache.ibatis.type.JdbcType;

/**
 * jsonb write handler for {@code rep_print_template.config} (report-print-template
 * design D3) - same shape as the {@code RepTempContentJsonbTypeHandler} precedent:
 * the column must hold a REAL jsonb object, so the serialized JSON re-binds with
 * {@code setObject(i, json, Types.OTHER)} instead of pgjdbc's VARCHAR route that
 * double-encodes a quoted scalar. Reads stay on the parent (string + Jackson parse
 * into {@code PrintTemplateConfig}, whose any-setter preserves unknown keys).
 * {@code PrintTemplate} carries {@code autoResultMap = true}.
 *
 * @author birdbro
 */
public class PrintTemplateConfigJsonbTypeHandler extends JacksonTypeHandler {

    /** MyBatis constructs field handlers with the mapped field's type. */
    public PrintTemplateConfigJsonbTypeHandler(Class<?> type) {
        super(type);
    }

    @Override
    public void setNonNullParameter(PreparedStatement ps, int i, Object parameter,
            JdbcType jdbcType) throws SQLException {
        ps.setObject(i, toJson(parameter), Types.OTHER);
    }
}
