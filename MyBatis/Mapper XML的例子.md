```xml
<mapper namespace="com.kuiliu.myBatisPlus.demo.mapper.StudentMapper">  
  <resultMap id="BaseResultMap" type="com.kuiliu.myBatisPlus.demo.Student">  
    <!--@mbg.generated-->  
    <!--@Table student-->  
    <id column="id" jdbcType="BIGINT" property="id" />  
    <result column="name" jdbcType="VARCHAR" property="name" />  
  </resultMap>  <sql id="Base_Column_List">  
    <!--@mbg.generated-->  
    id, `name`  
  </sql>  
  <select id="selectByPrimaryKey" parameterType="java.lang.Long" resultMap="BaseResultMap">  
    <!--@mbg.generated-->  
    select   
<include refid="Base_Column_List" />  
    from student  
    where id = #{id,jdbcType=BIGINT}  </select>  
  <delete id="deleteByPrimaryKey" parameterType="java.lang.Long">  
    <!--@mbg.generated-->  
    delete from student  
    where id = #{id,jdbcType=BIGINT}  </delete>  
  <insert id="insert" parameterType="com.kuiliu.myBatisPlus.demo.Student">  
    <!--@mbg.generated-->  
    insert into student (id, `name`)  
    values (#{id,jdbcType=BIGINT}, #{name,jdbcType=VARCHAR})  </insert>  
  <insert id="insertSelective" parameterType="com.kuiliu.myBatisPlus.demo.Student">  
    <!--@mbg.generated-->  
    insert into student  
    <trim prefix="(" suffix=")" suffixOverrides=",">  
      <if test="id != null">  
        id,  
      </if>  
      <if test="name != null">  
        `name`,  
      </if>  
    </trim>  
    <trim prefix="values (" suffix=")" suffixOverrides=",">  
      <if test="id != null">  
        #{id,jdbcType=BIGINT},  
      </if>  
      <if test="name != null">  
        #{name,jdbcType=VARCHAR},  
      </if>  
    </trim>  
  </insert>  
  <update id="updateByPrimaryKeySelective" parameterType="com.kuiliu.myBatisPlus.demo.Student">  
    <!--@mbg.generated-->  
    update student  
    <set>  
      <if test="name != null">  
        `name` = #{name,jdbcType=VARCHAR},  
      </if>  
    </set>  
    where id = #{id,jdbcType=BIGINT}  
  </update>  
  <update id="updateByPrimaryKey" parameterType="com.kuiliu.myBatisPlus.demo.Student">  
    <!--@mbg.generated-->  
    update student  
    set `name` = #{name,jdbcType=VARCHAR}    where id = #{id,jdbcType=BIGINT}  </update>  
</mapper>
```
